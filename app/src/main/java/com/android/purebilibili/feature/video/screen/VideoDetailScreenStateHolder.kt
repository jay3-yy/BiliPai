// 文件路径: feature/video/screen/VideoDetailScreen.kt
package com.android.purebilibili.feature.video.screen

import com.android.purebilibili.feature.video.playback.next.PlaybackSwitchKind
import com.android.purebilibili.feature.video.playback.next.PlaybackSwitch
import com.android.purebilibili.feature.video.playback.next.playbackStep
import com.android.purebilibili.feature.video.ui.section.switchKindFromDirection
import com.android.purebilibili.feature.video.ui.section.resolveCollectionSwitchKind

import com.android.purebilibili.feature.comment.rememberCommentLikeAction
import com.android.purebilibili.R
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.VideoDetailSettingsCache
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.core.ui.motion.continuityTween
import com.android.purebilibili.core.ui.components.appElasticPress


import com.android.purebilibili.feature.video.ambient.PlayerAmbientLayout
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.android.purebilibili.core.ui.resolveFilledButtonContainerColor
import com.android.purebilibili.core.ui.resolveFilledButtonContentColor
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.isMiuixNonGlassEnabled
import com.android.purebilibili.core.refresh.HistoryRefreshSuppression
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.util.toAdaptiveStrategySnapshot

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.OrientationEventListener
import android.view.Window
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.components.AppMorphingPlayPauseIcon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.android.purebilibili.core.ui.components.AppGlassMenuSource
import com.android.purebilibili.core.ui.components.appGlassMenuSource
import com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.android.purebilibili.data.model.response.BgmInfo
import com.android.purebilibili.data.model.CommentFraudStatus
import com.android.purebilibili.data.repository.VideoRepository
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState
import com.android.purebilibili.feature.video.player.shouldReclaimVideoPlaybackSession
import com.android.purebilibili.core.ui.rememberAppPlayerChromeProfile
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppWindowSystemUiController
import com.android.purebilibili.core.ui.getWindowNavigationBarColor
import com.android.purebilibili.core.ui.getWindowStatusBarColor
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.setWindowNavigationBarColor
import com.android.purebilibili.core.ui.setWindowStatusBarColor
//  已改用 AppContentColors.accent()

import com.android.purebilibili.data.model.response.RelatedVideo
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.model.response.UgcSeason
import com.android.purebilibili.data.model.response.VideoTag
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.feature.common.resolveIndexedVideoLazyKey
// Refactored UI components
import com.android.purebilibili.feature.video.ui.section.VideoTitleSection
import com.android.purebilibili.feature.video.ui.section.VideoTitleWithDesc
import com.android.purebilibili.feature.video.ui.section.UpInfoSection
import com.android.purebilibili.feature.video.ui.section.DescriptionSection
import com.android.purebilibili.feature.video.ui.section.ActionButtonsRow
import com.android.purebilibili.feature.video.ui.section.ActionButton
import com.android.purebilibili.feature.video.ui.components.RelatedVideosHeader
import com.android.purebilibili.feature.video.ui.components.RelatedVideoItem
import com.android.purebilibili.feature.video.ui.components.CoinDialog
import com.android.purebilibili.feature.video.ui.components.CollectionRow
import com.android.purebilibili.feature.video.ui.components.CollectionSheet
import com.android.purebilibili.feature.video.ui.components.PagesSelector
// Imports for moved classes
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackViewModel
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.feature.video.viewmodel.VideoComposerViewModel
import com.android.purebilibili.feature.video.viewmodel.VideoEngagementViewModel
import com.android.purebilibili.feature.video.viewmodel.VideoEngagementEvent
import com.android.purebilibili.feature.video.viewmodel.VideoSupplementViewModel
import com.android.purebilibili.feature.video.viewmodel.toEngagementSeed
import com.android.purebilibili.feature.video.viewmodel.toSupplementSeed
import com.android.purebilibili.feature.video.viewmodel.QualitySwitchFailureDialogState
import com.android.purebilibili.feature.video.viewmodel.CommentUiState
import com.android.purebilibili.feature.video.viewmodel.VideoCommentViewModel
import com.android.purebilibili.feature.video.danmaku.rememberDanmakuManager
import com.android.purebilibili.feature.video.playback.session.PlaybackPauseOwner
import com.android.purebilibili.feature.video.state.VideoPlayerState
import com.android.purebilibili.feature.video.state.rememberVideoPlayerState
import com.android.purebilibili.feature.video.state.shouldReuseMiniPlayerAtEntry
import com.android.purebilibili.feature.video.ui.section.VideoPlayerSection
import com.android.purebilibili.feature.video.ui.section.VideoPlayerSectionActions
import com.android.purebilibili.feature.video.ui.section.VideoPlayerSectionState
import com.android.purebilibili.feature.video.ui.section.resolveAllowLivePlayerSharedElementForMorph
import com.android.purebilibili.feature.video.ui.section.resolveNavigationLiveSurfaceTextureEnabled
import com.android.purebilibili.feature.video.ui.section.shouldKeepVideoPlaybackAwake
import com.android.purebilibili.feature.screenshot.AppScreenshotGestureBlockState
import com.android.purebilibili.feature.video.ui.components.ReplyHeader
import com.android.purebilibili.feature.video.ui.components.ReplyItemView
import com.android.purebilibili.feature.video.ui.components.CommentFraudResultDialog
import com.android.purebilibili.feature.video.ui.components.VideoCommentSheetHost
import com.android.purebilibili.feature.video.ui.components.commentThreadNavigationBlur
import com.android.purebilibili.feature.video.ui.components.VideoInlineSubReplyDetailContent

import com.android.purebilibili.feature.video.viewmodel.CommentSortMode  //  新增
import com.android.purebilibili.feature.video.ui.components.LikeBurstAnimation
import com.android.purebilibili.feature.video.ui.components.TripleSuccessAnimation
import com.android.purebilibili.feature.video.ui.components.VideoActionFeedbackHost
import com.android.purebilibili.feature.video.subtitle.SubtitleAutoPreference
import com.android.purebilibili.feature.video.subtitle.SubtitleDisplayMode
import com.android.purebilibili.feature.video.subtitle.resolveSubtitleDisplayModePreference
import com.android.purebilibili.feature.video.progress.PbpProgressData
import com.android.purebilibili.feature.video.usecase.playPlayerFromUserAction
import com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction
import com.android.purebilibili.feature.video.subtitle.resolveSubtitlePreferenceSession
import com.android.purebilibili.core.ui.components.AppButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
//  共享元素过渡
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.shape.RoundedCornerShape
import com.android.purebilibili.core.ui.LocalPredictiveBackGestureEnabled
import com.android.purebilibili.core.ui.LocalSharedTransitionScope
import com.android.purebilibili.core.ui.LocalVideoDetailNavigationTransitionScope
import com.android.purebilibili.navigation3.FreezeScrollableDuringPredictiveBack
import com.android.purebilibili.navigation3.LocalNavigationSharedContainerDestination
import com.android.purebilibili.core.ui.LocalAnimatedVisibilityScope
import com.android.purebilibili.core.ui.transition.LocalVideoCardTransitionBackgroundState
import com.android.purebilibili.core.ui.transition.LocalVideoSharedTransitionSpeedSettings
import com.android.purebilibili.core.ui.transition.LocalVideoTransitionAdaptiveInfo
import com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundPhase
import com.android.purebilibili.core.ui.transition.VideoSharedTransitionPlaybackIntent
import com.android.purebilibili.core.ui.transition.resolveVideoDetailShellOverlayCornerDp
import com.android.purebilibili.core.ui.transition.resolveVideoCardSharedTransitionMotionSpec
import com.android.purebilibili.core.ui.transition.resolveVideoCardSharedTransitionEnterEasing
import com.android.purebilibili.core.ui.transition.resolveVideoCardSharedTransitionReturnEasing
import com.android.purebilibili.core.ui.transition.resolveVideoCardDetailChromeAlpha
import com.android.purebilibili.core.ui.transition.resolveVideoCardSecondaryContentVisualFrame
import com.android.purebilibili.core.ui.transition.resolveVideoSharedTransitionPlaybackIntent
import com.android.purebilibili.core.ui.transition.resolveVideoSharedTransitionSourceCornerDp
import com.android.purebilibili.core.ui.transition.resolveVideoSharedTransitionVisualSpec
import com.android.purebilibili.core.ui.transition.shouldEnableVideoCoverSharedTransition
import com.android.purebilibili.core.ui.transition.shouldForceCoverOnlyForReturnOwnership
import com.android.purebilibili.core.ui.transition.shouldTreatLiveSurfaceRenderableForReturnMorph
import com.android.purebilibili.core.ui.transition.shouldUseVideoCardShellContainerTransform
import com.android.purebilibili.core.ui.transition.videoSharedElementBoundsTransformSpec
import com.android.purebilibili.core.ui.rememberAppCollectionIcon
import com.android.purebilibili.core.ui.rememberAppDownloadIcon
import com.android.purebilibili.core.ui.rememberAppMusicIcon
import com.android.purebilibili.core.ui.rememberAppPhotoIcon
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.player.PlaybackService
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.feature.video.player.PlaylistManager
import com.android.purebilibili.feature.video.player.PlaylistUiState
import com.android.purebilibili.feature.video.player.ExternalPlaylistSource
import com.android.purebilibili.feature.video.player.buildPipPlaybackRemoteActions
import com.android.purebilibili.feature.video.ui.overlay.PlayerProgress
import com.android.purebilibili.feature.video.ui.overlay.InlineVideoStatusBarBackdrop
import com.android.purebilibili.feature.video.ui.overlay.InlineStatusBarImage
import com.android.purebilibili.feature.video.ui.components.LocalPlayerPipEntryAction
import com.android.purebilibili.feature.video.ui.components.PlayerPipEntryAction
import com.android.purebilibili.feature.video.ui.overlay.rememberInlineVideoStatusBarState
import com.android.purebilibili.feature.video.ui.overlay.rememberVideoDetailOpeningCoverImage
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio
import com.android.purebilibili.core.ui.blur.shouldAllowRuntimeShaderBackedHazeEffect
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.util.CardPositionManager
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.applyPlayerRequestedOrientation
import com.android.purebilibili.core.util.restoreSeamlessRotationAnimationIfSupported
import com.android.purebilibili.core.util.isPictureInPicturePermissionGranted
import com.android.purebilibili.core.util.layoutHinges
import com.android.purebilibili.core.util.openPictureInPictureSettings
import com.android.purebilibili.core.util.resolveSafeAndroidPipRational
import com.android.purebilibili.core.util.resolvePlayerWindowOrientationPolicy
import com.android.purebilibili.feature.video.ui.overlay.VideoMiniPlayerMotion
import com.android.purebilibili.core.store.FullscreenMode
import com.android.purebilibili.core.store.AppOrientationPolicy
import com.android.purebilibili.core.util.WindowSizeClass
import com.android.purebilibili.core.util.PlayerPresentationPolicy
import com.android.purebilibili.core.util.AppWindowAdaptiveInfo
import com.android.purebilibili.core.util.AppDisplayContext

import coil3.compose.AsyncImage
import dev.chrisbanes.haze.HazeState
import com.android.purebilibili.feature.video.ui.components.DanmakuContextMenu
import com.android.purebilibili.feature.video.ui.components.DanmakuBlockActionTarget
import com.android.purebilibili.feature.video.ui.components.resolveDanmakuBlockActionFeedbackMessage
import com.android.purebilibili.feature.video.danmaku.appendDanmakuKeywordBlockRule
import com.android.purebilibili.feature.video.danmaku.appendDanmakuUserHashBlockRule
import com.android.purebilibili.feature.video.ui.components.InteractiveChoiceOverlay
import com.android.purebilibili.feature.video.ui.feedback.VideoFeedbackAnchor
import com.android.purebilibili.feature.video.ui.feedback.TripleCelebrationPlacement
import com.android.purebilibili.feature.video.ui.feedback.resolveQualityReminderPlacement
import com.android.purebilibili.feature.video.ui.feedback.resolveTripleCelebrationPlacement
import com.android.purebilibili.feature.video.ui.feedback.resolveVideoFeedbackPlacement
import com.android.purebilibili.feature.video.ui.section.resolveForcedReturnCoverSharedElementSourceRoute
import com.android.purebilibili.feature.video.viewmodel.PlayerToastPresentation
import kotlin.math.abs
import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.AppStatusPillBus

private const val CONTINUOUS_PLAYER_MORPH_DURATION_MILLIS = 240


@Composable
internal fun CollapsedPlayerNavigationBar(
    collapseProgress: State<Float>,
    player: Player,
    collapse: InlinePortraitPlayerCollapseState,
    topInset: Dp,
    onBack: () -> Unit,
    onHomeClick: () -> Unit,
    onMoreClick: () -> Unit,
    moreMenuSource: AppGlassMenuSource,
    modifier: Modifier = Modifier,
) {
    val useMiuixNonGlassChrome = isMiuixNonGlassEnabled()
    val action = rememberCollapsedPlayerAction(player)
    val playing = action == CollapsedPlayerAction.Pause
    val playLabel = stringResource(action.label)
    val clickLabel = if (playing) stringResource(R.string.w10b_pause) else playLabel
    val toolbarInteractive by remember(collapseProgress) {
        derivedStateOf { canInteractWithCollapsedPlayerPlayToolbar(collapseProgress.value) }
    }
    val toolbarSurface = MaterialTheme.colorScheme.surface.copy(alpha = 1f)
    Box(
        modifier = modifier.drawBehind {
            drawRect(
                color = if (toolbarInteractive) toolbarSurface else Color.Black,
                alpha = if (toolbarInteractive) 1f else resolveCollapsedPlayerMediaScrimAlpha(collapseProgress.value),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = resolveCollapsedPlayerToolbarAlpha(collapseProgress.value) }
                .then(if (toolbarInteractive) Modifier else Modifier.clearAndSetSemantics { }),
        ) {
            // 状态栏避让与 56dp 播放工具栏分开占位。
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topInset)
                    .background(toolbarSurface)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(toolbarSurface)
                    .clickable(
                        enabled = toolbarInteractive,
                        onClickLabel = clickLabel,
                        role = androidx.compose.ui.semantics.Role.Button,
                    ) { performCollapsedPlayerAction(player, collapse) },
            ) {
                Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (useMiuixNonGlassChrome) {
                        AppIconButton(
                            onClick = onBack,
                            enabled = toolbarInteractive,
                            modifier = Modifier.size(AppChromeSizeTokens.MinimumTouchTarget),
                        ) {
                            AppIcon(
                                rememberAppBackIcon(),
                                contentDescription = "返回",
                                tint = AppContentColors.primaryText(),
                            )
                        }
                    } else {
                        AppIconButton(
                            onClick = onBack,
                            enabled = toolbarInteractive,
                            modifier = Modifier.size(width = 42.dp, height = 34.dp).appElasticPress(),
                        ) {
                            AppIcon(
                                rememberAppBackIcon(),
                                contentDescription = "返回",
                                tint = AppContentColors.primaryText(),
                            )
                        }
                    }
                    if (useMiuixNonGlassChrome) {
                        AppIconButton(
                            onClick = onHomeClick,
                            enabled = toolbarInteractive,
                            modifier = Modifier.size(AppChromeSizeTokens.MinimumTouchTarget),
                        ) {
                            AppIcon(
                                Icons.Filled.Home,
                                contentDescription = "首页",
                                tint = AppContentColors.primaryText(),
                            )
                        }
                    } else {
                        AppIconButton(
                            onClick = onHomeClick,
                            enabled = toolbarInteractive,
                            modifier = Modifier.size(width = 42.dp, height = 34.dp).appElasticPress(),
                        ) {
                            AppIcon(
                                Icons.Filled.Home,
                                contentDescription = "首页",
                                tint = AppContentColors.primaryText(),
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.align(Alignment.Center)
                        .padding(horizontal = if (useMiuixNonGlassChrome) AppChromeSizeTokens.MinimumTouchTarget * 2 else 84.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppMorphingPlayPauseIcon(
                        isPlaying = playing,
                        contentDescription = null,
                        tint = AppContentColors.accent(),
                        modifier = Modifier.size(22.dp),
                    )
                    AppText(
                        playLabel,
                        color = AppContentColors.accent(),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                if (useMiuixNonGlassChrome) {
                    AppIconButton(
                        onClick = onMoreClick,
                        enabled = toolbarInteractive,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(AppChromeSizeTokens.MinimumTouchTarget)
                            .appGlassMenuSource(
                                moreMenuSource,
                                onOpen = onMoreClick,
                                enabled = toolbarInteractive,
                                trackAnchorWhenDisabled = true,
                            ),
                    ) {
                        AppIcon(
                            Icons.Filled.MoreVert,
                            contentDescription = "更多设置",
                            tint = AppContentColors.primaryText(),
                        )
                    }
                } else {
                    AppIconButton(
                        onClick = onMoreClick,
                        enabled = toolbarInteractive,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(width = 42.dp, height = 34.dp)
                            .appElasticPress()
                            .appGlassMenuSource(
                                moreMenuSource,
                                onOpen = onMoreClick,
                                enabled = toolbarInteractive,
                                trackAnchorWhenDisabled = true,
                            ),
                    ) {
                        AppIcon(
                            Icons.Filled.MoreVert,
                            contentDescription = "更多设置",
                            tint = AppContentColors.primaryText(),
                        )
                    }
                }
            }
        }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@OptIn(
    ExperimentalSharedTransitionApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class
)
@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
internal fun VideoDetailScreenStateHolder(
    bvid: String,
    cid: Long = 0L,
    coverUrl: String = "",
    title: String = "",
    startInFullscreen: Boolean = false,
    startAudioFromRoute: Boolean = false,
    autoEnterPortraitFromRoute: Boolean = false,
    initialVerticalFromRoute: Boolean = false,
    directPortraitEntryFromRoute: Boolean = false,
    resumePositionMsFromRoute: Long = 0L,
    linkStartPositionMs: Long? = null,
    suppressPortraitAutoEnter: Boolean = false,
    initialAutoPlayFromRoute: Boolean? = null,
    openCommentRootRpidFromRoute: Long = 0L,
    openCommentTargetRpidFromRoute: Long = 0L,
    sourceRouteForSharedElement: String? = null,
    keepLoadedContentForBackPreview: Boolean = false,
    bindLivePlayerForBackPreview: Boolean = keepLoadedContentForBackPreview,
    predictiveBackCancelRecoveryGeneration: Int = 0,
    isReturningFromDetail: Boolean = false,
    isQuickReturningFromDetail: Boolean = false,
    onMarkReturningFromDetail: () -> Unit = {},
    onClearReturningFromDetail: () -> Unit = {},
    transitionEnabled: Boolean = false,
    transitionEnterDurationMillis: Int = 320,
    onBack: () -> Unit,
    onHomeClick: () -> Unit = onBack,
    onNavigateToAudioMode: () -> Unit = {},
    onNavigateToSearch: () -> Unit = {},
    onSearchKeywordClick: (String) -> Unit = {},
    onOpenBilibiliLink: ((String) -> Unit)? = null,
    onRedirectToBangumi: ((String) -> Unit)? = onOpenBilibiliLink,
    onVideoClick: (bvid: String, options: android.os.Bundle?, onCommitted: () -> Unit) -> Unit,
    onReplaceVideoDetail: (String, Long, String, Long) -> Boolean = { _, _, _, _ -> false },
    onUpClick: (Long) -> Unit = {},
    onUpClickWithVideo: ((Long, String) -> Unit)? = null,
    miniPlayerManager: MiniPlayerManager? = null,
    isInPipMode: Boolean = false,
    isVisible: Boolean = true,
    isPlaybackSessionActive: Boolean = isVisible,
    isOrientationOwner: Boolean = isVisible && !keepLoadedContentForBackPreview,
    onImmersivePlaybackChanged: (Boolean) -> Unit = {},
    onPlaybackIdentityChanged: (String, Long) -> Unit = { _, _ -> },
    viewModel: VideoPlaybackViewModel = viewModel(),
    engagementViewModel: VideoEngagementViewModel = viewModel(),
    composerViewModel: VideoComposerViewModel = viewModel(),
    supplementViewModel: VideoSupplementViewModel = viewModel(),
    commentViewModel: VideoCommentViewModel = viewModel(),
    onBgmClick: (BgmInfo) -> Unit = {},
    takePreparedPlayer: (() -> androidx.media3.exoplayer.ExoPlayer?)? = null,
    horizontalAdaptationEnabled: State<Boolean>,
) {
    // 详情页打开期间抑制历史/收藏列表刷新:播放心跳会持续触发
    // HistoryRefreshBus,若父级列表在预测性返回手势动画中重新加载,
    // 元素位置中途平移会导致返回表现异常。退出详情页(含返回完成)
    // 后恢复,抑制期间遗漏的刷新在恢复时补发一次。
    DisposableEffect(Unit) {
        HistoryRefreshSuppression.suppress()
        onDispose {
            HistoryRefreshSuppression.resume()
        }
    }

    val context = LocalContext.current
    com.android.purebilibili.core.performance.PerformanceScreenProbe("video")
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val configuration = LocalConfiguration.current
    // 设置仍按生命周期实时收集；固定冷 Flow 身份，避免正文/播放状态重组时
    // 反复取消并重启 DataStore 映射与订阅。
    val directPortraitEntryEnabledState = remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getAutoPortraitFullscreen(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val homeUpBadgesVisibleState = remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getHomeUpBadgesVisible(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    // 默认由封面承接卡片开合，只有实时画面转场才需要可合成的 SDR 视频。
    val isPlayerSurfaceReady = true
    val videoTransitionAdaptiveInfo = LocalVideoTransitionAdaptiveInfo.current
    val (liveSurfaceCardTransitionEnabled, allowLivePlayerSharedElement) =
        rememberDetailSurfaceTransition(bvid, transitionEnabled)
    val motionSpec = remember(transitionEnterDurationMillis) {
        resolveVideoDetailMotionSpec(transitionEnterDurationMillis)
    }
    val sharedTransitionSpeedSettings = LocalVideoSharedTransitionSpeedSettings.current
    val homeSharedTransitionMotionSpec = remember(
        sourceRouteForSharedElement,
        transitionEnabled,
        sharedTransitionSpeedSettings,
        isQuickReturningFromDetail,
        videoTransitionAdaptiveInfo,
    ) {
        resolveVideoCardSharedTransitionMotionSpec(
            sourceRoute = sourceRouteForSharedElement,
            transitionEnabled = transitionEnabled,
            speedSettings = sharedTransitionSpeedSettings,
            isQuickReturn = isQuickReturningFromDetail,
            adaptiveInfo = videoTransitionAdaptiveInfo,
        )
    }
    val videoCardDepthBackgroundState = LocalVideoCardTransitionBackgroundState.current
    val scopedHeroDriver = com.android.purebilibili.core.ui.transition.LocalMiuixVideoCardTransitionState.current
    val entryHeroDriver = scopedHeroDriver
        .takeIf {
            isVideoDetailEntryActiveMiuixTransitionSource(
                sourceRouteForSharedElement, videoCardDepthBackgroundState.sourceRouteProvider(),
                miuixTransitionEnabled = it.enabled,
            )
        }
    val frozenTransitionSourceCornerDp =
        videoCardDepthBackgroundState.sourceCornerDpProvider()
    val sharedTransitionSourceCornerDp = remember(
        sourceRouteForSharedElement,
        frozenTransitionSourceCornerDp,
    ) {
        frozenTransitionSourceCornerDp
            ?: resolveVideoSharedTransitionSourceCornerDp(sourceRouteForSharedElement)
    }
    val autoPlayOnOpenEnabledState = remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getClickToPlay(context)
    }.collectAsStateWithLifecycle(
            initialValue = remember(context) { com.android.purebilibili.core.store.SettingsManager.getClickToPlaySync(context) }
        )
    val autoPlayOnOpenEnabled by autoPlayOnOpenEnabledState
    val videoSharedPlaybackIntent = remember(autoPlayOnOpenEnabled, startAudioFromRoute) {
        resolveVideoSharedTransitionPlaybackIntent(
            clickToPlayEnabled = autoPlayOnOpenEnabled,
            forceImmediatePlayback = startAudioFromRoute
        )
    }
    val navigationOwnsSharedContainer = LocalNavigationSharedContainerDestination.current
    val routeSheetMotion = remember(sourceRouteForSharedElement, transitionEnabled, navigationOwnsSharedContainer) {
        resolveVideoDetailRouteSheetMotion(
            sourceRoute = sourceRouteForSharedElement,
            transitionEnabled = transitionEnabled,
            navigationOwnsSharedContainer = navigationOwnsSharedContainer,
        )
    }
    val presentationState = rememberVideoDetailPresentationState(
        routeBvid = bvid,
        initialCid = 0L,
        initialPortraitFullscreen = !suppressPortraitAutoEnter && shouldStartInPortraitFullscreenFromRouteHint(
            autoEnterPortraitFromRoute = autoEnterPortraitFromRoute,
            startAudioFromRoute = startAudioFromRoute,
            initialVerticalFromRoute = initialVerticalFromRoute,
            directPortraitEntryFromRoute = directPortraitEntryFromRoute,
        ),
        initialPipMode = isInPipMode,
    )
    val uiStateHandle = viewModel.uiState.collectAsStateWithLifecycle()
    val uiState by uiStateHandle
    val bangumiRedirect = ((uiState as? VideoPlaybackUiState.Error)?.error
        as? com.android.purebilibili.data.model.VideoLoadError.BangumiRedirect)?.url
    val latestOnRedirectToBangumi by rememberUpdatedState(onRedirectToBangumi)
    LaunchedEffect(bvid, bangumiRedirect, isVisible) {
        if (isVisible && bangumiRedirect != null) {
            latestOnRedirectToBangumi?.invoke(bangumiRedirect)
        }
    }
    val shareInfo = (uiState as? VideoPlaybackUiState.Success)?.info
    // 跳转锁比播放器离开态保留更久；返回落位后才允许相关推荐再次记录来源像素。
    var hasCommittedRelatedVideoNavigation by remember(bvid) { mutableStateOf(false) }
    // 返回预览可以保活播放器，但屏幕方向只由当前导航页控制。
    val orientationRequestsAllowed = isOrientationOwner && !hasCommittedRelatedVideoNavigation
    val latestOrientationRequestsAllowed = rememberUpdatedState(orientationRequestsAllowed)
    val relatedNavigationPageVisible = rememberUpdatedState(isVisible)
    val latestHasCommittedRelatedNavigation = rememberUpdatedState(hasCommittedRelatedVideoNavigation)
    val relatedVideoNavigationAllowedProvider = remember(videoCardDepthBackgroundState) {
        {
            relatedNavigationPageVisible.value && !latestHasCommittedRelatedNavigation.value &&
                canReleaseRelatedVideoNavigation(
                    phase = videoCardDepthBackgroundState.phaseProvider(),
                    gestureInProgress = videoCardDepthBackgroundState.isReturnGestureInProgressProvider(),
                    gestureRestoreInProgress = videoCardDepthBackgroundState.isGestureRestoreInProgressProvider(),
                )
        }
    }
    val replyShareContext = remember(
        shareInfo?.bvid,
        shareInfo?.title,
        shareInfo?.pic,
        shareInfo?.cid,
        shareInfo?.pages,
    ) {
        shareInfo?.let {
            com.android.purebilibili.feature.share.videoReplyShareContext(
                bvid = it.bvid,
                title = it.title,
                cover = it.pic,
                page = it.pages.indexOfFirst { page -> page.cid == it.cid }.coerceAtLeast(0) + 1,
            )
        }
    }
    val favoriteFolderMenuAnchor = com.android.purebilibili.feature.video.ui.components.rememberFavoriteFolderMenuAnchor()
    val detailState by viewModel.detailState.collectAsStateWithLifecycle()
    // Keep the handle here; only the mounted info/content scopes read the progress value.
    // Download ticks must not invalidate the transition/player state-holder scope.
    val downloadProgress = viewModel.downloadProgress.collectAsStateWithLifecycle()
    val subjectSnapshotState = viewModel.subjectSnapshot.collectAsStateWithLifecycle()
    // Retain State handles in this root; render slots below own payload reads so comment,
    // engagement and composer updates cannot invalidate the transition setup and effects.
    val engagementStateHandle = engagementViewModel.uiState.collectAsStateWithLifecycle()
    val favoriteFolderSaveEventState = viewModel.favoriteFolderSaveEvent.collectAsStateWithLifecycle()
    val favoriteQuickSaveDefaultFolderState = remember(context) {
        com.android.purebilibili.core.store.FavoriteInteractionSettingsStore
            .getQuickSaveDefaultFolder(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val detailSnackbarHostState = remember { SnackbarHostState() }
    val favoriteFeedbackScope = rememberCoroutineScope()
    val favoriteFeedbackVisible = rememberUpdatedState(isVisible && !keepLoadedContentForBackPreview)
    val quickSaveFavorite = remember(viewModel, engagementViewModel) {
        {
            engagementViewModel.quickSaveFavorite { subject, accountSession ->
                favoriteFeedbackScope.launch {
                    if (!favoriteFeedbackVisible.value || subjectSnapshotState.value != subject ||
                        !com.android.purebilibili.feature.video.viewmodel.matchesVideoEngagementAccount(accountSession)
                    ) return@launch
                    detailSnackbarHostState.currentSnackbarData?.dismiss()
                    val result = detailSnackbarHostState.showSnackbar(
                        message = "已收藏到默认收藏夹",
                        actionLabel = "更改",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed && favoriteFeedbackVisible.value &&
                        subjectSnapshotState.value == subject &&
                        engagementViewModel.uiState.value.isFavorited &&
                        com.android.purebilibili.feature.video.viewmodel.matchesVideoEngagementAccount(accountSession)
                    ) {
                        viewModel.showFavoriteFolderDialog(requestedAid = subject.aid)
                    }
                }
            }
        }
    }
    var selectedSwitch by remember(viewModel) { mutableStateOf<PlaybackSwitch?>(null) }
    DisposableEffect(viewModel, presentationState) {
        viewModel.setPageIdentityCommitListener { target ->
            selectedSwitch = target
            presentationState.syncPlaybackIdentity(target.bvid, target.cid)
        }
        onDispose {
            viewModel.setPageIdentityCommitListener(null)
        }
    }
    val playbackActions = remember(viewModel, engagementViewModel, context, presentationState) {
        createVideoDetailPlaybackActions(viewModel, engagementViewModel, presentationState, context)
    }
    val engagementActions = remember(engagementViewModel, viewModel) {
        VideoDetailEngagementActions(
            toggleFollow = engagementViewModel::toggleFollow,
            followOwner = engagementViewModel::followOwner,
            toggleFavorite = engagementViewModel::toggleFavorite,
            onFavoriteAction = { isLongPress ->
                when (
                    resolveVideoFavoriteAction(
                        entryPoint = VideoFavoriteEntryPoint.DetailActionRow,
                        isLongPress = isLongPress,
                        quickSaveDefaultFolder = favoriteQuickSaveDefaultFolderState.value,
                    )
                ) {
                    VideoFavoriteAction.ToggleFavorite -> quickSaveFavorite()
                    VideoFavoriteAction.OpenFavoriteFolders -> viewModel.showFavoriteFolderDialog()
                }
            },
            toggleLike = engagementViewModel::toggleLike,
            toggleDislike = engagementViewModel::toggleDislike,
            openCoinDialog = engagementViewModel::openCoinDialog,
            doTripleAction = engagementViewModel::doTripleAction,
            toggleWatchLater = engagementViewModel::toggleWatchLater
        )
    }
    val likeComment = rememberCommentLikeAction(commentViewModel::likeComment)
    val commentActions = remember(commentViewModel, likeComment) {
        createVideoDetailCommentActions(commentViewModel, likeComment)
    }

    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    var isNavigatingToVideo by presentationState.navigatingToVideoState
    var isNavigatingToAudioMode by presentationState.navigatingToAudioModeState
    var isNavigatingToMiniMode by presentationState.navigatingToMiniModeState
    var hasAutoEnteredAudioMode by rememberSaveable { mutableStateOf(false) }
    var hasAutoEnteredPortraitFromRoute by rememberSaveable(bvid) { mutableStateOf(false) }
    LaunchedEffect(isVisible, isNavigatingToAudioMode) {
        if (isVisible && isNavigatingToAudioMode) {
            // The retained detail entry is active again after audio mode popped. Do not leave
            // later navigation/disposal permanently classified as an audio hand-off.
            presentationState.clearNavigatingToAudioMode()
        }
    }
    // 路由要求直达竖屏全屏时，立刻盖过可能被 saveable 复写的详情态。
    LaunchedEffect(
        bvid,
        autoEnterPortraitFromRoute,
        initialVerticalFromRoute,
        directPortraitEntryFromRoute,
        startAudioFromRoute,
        suppressPortraitAutoEnter,
    ) {
        if (
            !suppressPortraitAutoEnter && shouldStartInPortraitFullscreenFromRouteHint(
                autoEnterPortraitFromRoute = autoEnterPortraitFromRoute,
                startAudioFromRoute = startAudioFromRoute,
                initialVerticalFromRoute = initialVerticalFromRoute,
                directPortraitEntryFromRoute = directPortraitEntryFromRoute,
            )
        ) {
            presentationState.setPortraitFullscreen(true)
            hasAutoEnteredPortraitFromRoute = true
        }
    }
    var hasHandledCommentRootFromRoute by rememberSaveable(
        bvid,
        openCommentRootRpidFromRoute,
        openCommentTargetRpidFromRoute
    ) { mutableStateOf(false) }
    // 🔄 [Seamless Playback] Internal BVID state to support seamless switching in portrait mode
    var currentBvid by presentationState.currentBvidState
    var currentBvidCid by presentationState.currentCidState
    var landscapeCommentPanelVisible by rememberSaveable(currentBvid) { mutableStateOf(false) }
    var preserveLandscapeOnNavigationBack by remember { mutableStateOf(false) }
    var landscapeCommentPanelOnLeft by rememberSaveable(currentBvid) { mutableStateOf(false) }
    val landscapeCommentCloseProgress = remember(currentBvid) { mutableFloatStateOf(1f) }
    // Episode cover captured at collection/playlist in-page switch (survives Loading.Initial).
    var pendingInPageSwitchCoverUrl by rememberSaveable { mutableStateOf("") }
    var isPipMode by presentationState.pipModeState
    var isPortraitFullscreen by presentationState.portraitFullscreenState
    var selectedVideoContentTabIndex by presentationState.selectedTabIndexState
    val playbackTargetCid = resolveVideoDetailPlaybackTargetCid(
        routeBvid = bvid,
        routeCid = cid,
        currentBvid = currentBvid,
        currentBvidCid = currentBvidCid
    )
    // Shared portrait fullscreen can switch the player to another video without mutating
    // the inline route's currentBvid; keep the live playback identity accessible to exit hooks.
    val activePlaybackIdentityRef = remember {
        object {
            var bvid: String = currentBvid
            var cid: Long = playbackTargetCid
        }
    }
    val collapseState = rememberInlinePortraitPlayerCollapseState(currentBvid)
    androidx.compose.runtime.SideEffect { collapseState.bindMedia(playbackTargetCid) }
    val introListState = rememberSaveable(currentBvid, saver = LazyListState.Saver) {
        LazyListState()
    }
    val detailContentState = remember(uiState, detailState, currentBvid, playbackTargetCid) {
        detailState.contentSnapshot(uiState, currentBvid, playbackTargetCid)
    }
    VideoDetailDomainEffects(
        context = context,
        isVisible = isVisible,
        uiState = detailContentState ?: uiState,
        watchLaterSourceBvid = bvid.takeIf {
            sourceRouteForSharedElement == com.android.purebilibili.navigation.ScreenRoutes.WatchLater.route
        },
        subjectSnapshotState = subjectSnapshotState,
        favoriteFolderSaveEventState = favoriteFolderSaveEventState,
        playbackViewModel = viewModel,
        engagementViewModel = engagementViewModel,
        composerViewModel = composerViewModel,
        supplementViewModel = supplementViewModel,
    )
    VideoOnlineCountVisibilityEffect(
        viewModel = viewModel,
        bvid = currentBvid,
        cid = playbackTargetCid,
        pageActive = isVisible && !keepLoadedContentForBackPreview && !isPipMode && !isPortraitFullscreen,
    )
    // 📐 大屏与分离式折叠姿态使用分栏；紧凑高度强制回退单栏。
    val windowSizeClass = com.android.purebilibili.core.util.LocalWindowSizeClass.current
    val appWindowAdaptiveInfo =
        com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current
    val displayContext = appWindowAdaptiveInfo.displayContext
    val effectiveLayoutWidthDp = windowSizeClass.widthDp.value.takeIf { it > 0f }
        ?: configuration.screenWidthDp.toFloat()
    val effectiveLayoutHeightDp = windowSizeClass.heightDp.value.takeIf { it > 0f }
        ?: configuration.screenHeightDp.toFloat()
    val appOrientationPolicy = com.android.purebilibili.core.util.LocalAppOrientationPolicy.current
    val effectiveHorizontalAdaptation =
        com.android.purebilibili.core.util.resolveEffectiveHorizontalAdaptationEnabled(
            horizontalAdaptationEnabled = horizontalAdaptationEnabled.value,
            appOrientationPolicy = appOrientationPolicy,
        )
    val useTabletLayout = appWindowAdaptiveInfo.shouldAvoidHinge || (
        effectiveHorizontalAdaptation && shouldUseLargeScreenVideoLayout(
            windowWidthDp = effectiveLayoutWidthDp,
            windowHeightDp = effectiveLayoutHeightDp,
            horizontalAdaptationEnabled = true,
            isFoldableCoverWindow = displayContext.isFoldableCoverWindow,
        )
    )

    val commentListState = rememberDetailCommentListState(currentBvid, useTabletLayout)
    // 横屏评论面板必须用独立列表状态：与竖屏共用时，转全屏途中横屏列表被销毁
    // 会让共享 state 的滚动互斥锁卡死，回竖屏后评论区划不动。
    val landscapeCommentListState = rememberSaveable(currentBvid, saver = LazyListState.Saver) {
        LazyListState()
    }
    val videoContentPagerState: PagerState = key(currentBvid) {
        rememberPagerState(
            initialPage = resolveVideoContentInitialPage(selectedVideoContentTabIndex),
            pageCount = { 2 },
        )
    }
    FreezeScrollableDuringPredictiveBack(introListState)
    FreezeScrollableDuringPredictiveBack(commentListState)
    FreezeScrollableDuringPredictiveBack(landscapeCommentListState)
    FreezeScrollableDuringPredictiveBack(videoContentPagerState)
    var relatedParentUiSnapshot by remember(currentBvid) {
        mutableStateOf<VideoDetailParentUiSnapshot?>(null)
    }
    var relatedParentWasCovered by remember(currentBvid) { mutableStateOf(false) }

    val entryRootAnimatedVisibilityScope = LocalAnimatedVisibilityScope.current
    val entryRootSharedTransitionScope = LocalSharedTransitionScope.current
    val entryNavigationTransitionScope = LocalVideoDetailNavigationTransitionScope.current
    val latestEntryTransition = rememberUpdatedState(entryNavigationTransitionScope)
    val detailShellSharedBoundsEnabledForEntry = shouldUseVideoCardShellContainerTransform(
        sourceRoute = sourceRouteForSharedElement,
        transitionEnabled = transitionEnabled,
        hasSharedTransitionScope = entryRootSharedTransitionScope != null,
        hasAnimatedVisibilityScope = entryRootAnimatedVisibilityScope != null
    )
    // 有列表来源时默认按 shell morph 进场：即使首帧 AVS 尚未挂上，也先 defer 重内容。
    val shellSharedBoundsLikely =
        transitionEnabled && !sourceRouteForSharedElement.isNullOrBlank()
    val reuseFromMiniPlayerAtEntry = remember(currentBvid, playbackTargetCid, miniPlayerManager) {
        val manager = miniPlayerManager
        if (manager == null) {
            false
        } else {
            shouldReuseMiniPlayerAtEntry(
                isMiniPlayerActive = manager.isActive,
                miniPlayerBvid = manager.currentBvid,
                miniPlayerCid = manager.currentCid,
                hasMiniPlayerInstance = manager.player != null,
                requestBvid = currentBvid,
                requestCid = playbackTargetCid
            )
        }
    }
    val deferVideoDetailEntryContent = shouldDeferVideoDetailContentUntilEntryTransitionFinished(
        transitionEnabled = transitionEnabled,
        detailShellSharedBoundsEnabled = detailShellSharedBoundsEnabledForEntry ||
            shellSharedBoundsLikely,
        isReturningFromDetail = isReturningFromDetail,
        hasNavigationTransitionScope = entryNavigationTransitionScope != null,
    )
    val entryTransitionFinished = rememberVideoDetailEntryTransitionFinished(
        deferLoad = deferVideoDetailEntryContent,
        sharedTransitionScope = entryRootSharedTransitionScope,
        animatedVisibilityScope = entryRootAnimatedVisibilityScope,
        fallbackDurationMillis = homeSharedTransitionMotionSpec.durationMillis,
        heroDriver = entryHeroDriver,
        navigationTransitionScope = entryNavigationTransitionScope,
    )

    fun markSecondaryNavigationLeave(expectedBvid: String = currentBvid) {
        miniPlayerManager?.markLeavingByNavigation(expectedBvid = expectedBvid)
    }

    var hasStartedCurrentVideoPlayback by rememberSaveable(currentBvid) {
        mutableStateOf(false)
    }
    val navigateToUserSpaceFromVideo: (Long) -> Unit = { mid ->
        val locateBvid = currentBvid.takeIf { hasStartedCurrentVideoPlayback }.orEmpty()
        onUpClickWithVideo?.invoke(mid, locateBvid) ?: onUpClick(mid)
    }

    val navigateToSearchFromVideo: () -> Unit = {
        onNavigateToSearch()
    }

    val navigateToSearchKeywordFromVideo: (String) -> Unit = { keyword ->
        onSearchKeywordClick(keyword)
    }

    // 与播放器/Overlay 共用当前 bvid Session；同页切集/相关推荐 push 前清掉旧弹幕会话，
    // 避免新页 DanmakuView 绑定时把旧片缓存闪上去或卡在未重放状态。
    val sharedDanmakuManager = rememberDanmakuManager(currentBvid)

    fun switchVideoInCurrentDetailPage(
        targetBvid: String,
        targetCid: Long,
        autoPlay: Boolean = true,
        kind: PlaybackSwitchKind? = null,
        targetCover: String = "",
    ) {
        val normalizedBvid = targetBvid.trim()
        if (normalizedBvid.isBlank()) return
        val safeCid = targetCid.coerceAtLeast(0L)
        val success = uiState as? VideoPlaybackUiState.Success
        if (success?.info?.bvid == normalizedBvid && (safeCid <= 0L || success.info.cid == safeCid)) {
            return
        }
        if (success?.info?.bvid == normalizedBvid) {
            val pageIndex = resolveInitialPageIndex(
                requestedCid = safeCid,
                currentCid = success.info.cid,
                pages = success.info.pages,
            )
            if (pageIndex != null) {
                // 合集中的分 P 直达复用选集切换，成功后统一提交 CID 和媒体状态。
                viewModel.switchPageWithIntent(pageIndex, kind, autoPlay = autoPlay)
                return
            }
        }
        // Capture episode cover before Success is replaced by Loading.
        val switchedCover = resolveUgcSeasonEpisodeCoverUrl(
            ugcSeason = success?.info?.ugc_season,
            targetBvid = normalizedBvid,
            targetCid = safeCid
        )
        pendingInPageSwitchCoverUrl = switchedCover.ifBlank { targetCover }
        selectedSwitch = PlaybackSwitch(
            normalizedBvid, safeCid,
            kind ?: resolveCollectionSwitchKind(success?.info, normalizedBvid, safeCid),
        )
        viewModel.clearPlayerAdvance()
        sharedDanmakuManager.clearForVideoChange()
        presentationState.switchVideo(normalizedBvid, safeCid)
        viewModel.loadVideo(
            bvid = normalizedBvid,
            cid = safeCid,
            autoPlay = autoPlay
        )
    }

    fun selectQueueItem(index: Int, item: PlaylistItem) {
        val previousIndex = PlaylistManager.currentIndex.value
        PlaylistManager.playAt(index)
        switchVideoInCurrentDetailPage(
            targetBvid = item.bvid,
            targetCid = 0L,
            targetCover = item.cover,
            kind = playbackStep(index > previousIndex),
        )
    }

    // 导航 lambda 需要读到「点击那刻」的全屏状态与切集轴向，而 isFullscreenMode 在下方才计算，
    // 用 state 桥接（由下方 LaunchedEffect 同步）。
    val relatedNavStartInFullscreen = remember { mutableStateOf(false) }
    val relatedNavSwitchAxis = remember {
        mutableStateOf(com.android.purebilibili.feature.video.ui.section.PlayerMediaSwitchAxis.Horizontal)
    }
    val relatedCommit = remember(currentBvid, playbackTargetCid) { RelatedVideoNavigationCommit() }
    DisposableEffect(relatedCommit, isVisible) {
        onDispose { relatedCommit.invalidate() }
    }
    val navigateToRelatedVideo = remember(
        relatedCommit,
        onVideoClick,
        viewModel,
        miniPlayerManager,
        uiState,
        currentBvid,
        playbackTargetCid,
        sharedDanmakuManager,
        introListState,
        commentListState,
        selectedVideoContentTabIndex,
    ) {
        { targetBvid: String, options: android.os.Bundle? ->
            com.android.purebilibili.core.util.Logger.d("VideoInputTrace") {
                "related_click committed=$hasCommittedRelatedVideoNavigation visible=$isVisible"
            }
            val success = uiState as? VideoPlaybackUiState.Success
            val explicitCid = options?.getLong(VIDEO_NAV_TARGET_CID_KEY) ?: 0L
            val resolvedCid = resolveNavigationTargetCid(
                targetBvid = targetBvid,
                explicitCid = explicitCid,
                relatedVideos = success?.related.orEmpty(),
                ugcSeason = success?.info?.ugc_season
            )
            com.android.purebilibili.core.util.Logger.d(
                "VideoDetailScreen",
                "navigateToRelatedVideo: current=${success?.info?.bvid ?: "unknown"} target=$targetBvid explicitCid=$explicitCid resolvedCid=$resolvedCid"
            )
            if (
                shouldSwitchCollectionVideoInsideCurrentDetailPage(
                    targetBvid = targetBvid,
                    currentBvid = success?.info?.bvid ?: currentBvid,
                    ugcSeason = success?.info?.ugc_season,
                    fromRecommendation = options?.getBoolean(VIDEO_NAV_FROM_RECOMMENDATION_KEY) == true,
                )
            ) {
                relatedCommit.invalidate()
                miniPlayerManager?.isNavigatingToVideo = false
                switchVideoInCurrentDetailPage(
                    targetBvid = targetBvid,
                    targetCid = resolvedCid,
                    autoPlay = true,
                    kind = when {
                        options?.containsKey(VIDEO_NAV_FORWARD_KEY) == true ->
                            playbackStep(options.getBoolean(VIDEO_NAV_FORWARD_KEY))
                        else -> switchKindFromDirection(resolveVideoNavigationSwitchDirection(options))
                    },
                    targetCover = options?.getString(VIDEO_NAV_COVER_URL_KEY).orEmpty(),
                )
            } else {
                if (!hasCommittedRelatedVideoNavigation) {
                    val recommendation = options?.getBoolean(VIDEO_NAV_FROM_RECOMMENDATION_KEY) == true
                    val parentBvid = success?.info?.bvid ?: currentBvid
                    val explicitSwitchDirection = resolveVideoNavigationSwitchDirection(options)
                    val resolvedNavSwitchDirection = when {
                        explicitSwitchDirection.isNotEmpty() -> explicitSwitchDirection
                        options?.containsKey(VIDEO_NAV_FORWARD_KEY) == true ->
                            com.android.purebilibili.feature.video.ui.section.resolveSwitchDirection(
                                playbackStep(options.getBoolean(VIDEO_NAV_FORWARD_KEY)),
                                relatedNavSwitchAxis.value,
                            ).wireValue
                        relatedNavStartInFullscreen.value ->
                            com.android.purebilibili.feature.video.ui.section.resolveSwitchDirection(
                                PlaybackSwitchKind.Forward,
                                relatedNavSwitchAxis.value,
                            ).wireValue
                        else -> ""
                    }
                    // 全屏中跳下一个视频：新详情页继承全屏意图与目标封面，避免中途掉出全屏、
                    // 也避免首帧前无封面承接。同页切集由上面的分支处理，不受这里影响。
                    val navOptions = buildVideoNavigationOptions(
                        base = options,
                        targetCid = resolvedCid,
                        coverUrl = resolveNavigationTargetCoverUrl(
                            targetBvid = targetBvid,
                            relatedVideos = success?.related.orEmpty(),
                            ugcSeason = success?.info?.ugc_season,
                            targetCid = resolvedCid,
                        ),
                        startInFullscreen = relatedNavStartInFullscreen.value,
                        // 相关推荐列表加载时已预热过判定，这里同步取缓存，
                        // 让新详情页首帧直接进入正确布局，不再先铺横屏。
                        isVertical = VideoRepository.getCachedVerticalFlag(targetBvid),
                        switchDirection = resolvedNavSwitchDirection.takeIf { it.isNotEmpty() },
                    )

                    // 离线、鉴权取消或请求过期时不会提交，原页继续播放并保留弹幕与滚动状态。
                    val commit = relatedCommit.prepare {
                        relatedParentWasCovered = false
                        if (recommendation) {
                            collapseState.holdForRelatedNavigation()
                            if (introListState.isScrollInProgress) {
                                introListState.requestScrollToItem(
                                    introListState.firstVisibleItemIndex, introListState.firstVisibleItemScrollOffset,
                                )
                            }
                        }
                        relatedParentUiSnapshot = captureVideoDetailParentUiSnapshot(
                            pausedForCollapse = collapseState.lastLayoutPaused.takeIf { recommendation },
                            targetBvid = if (recommendation) targetBvid else "",
                            targetCid = explicitCid,
                            videos = success?.related.orEmpty(),
                            selectedTabIndex = selectedVideoContentTabIndex,
                            introListState = introListState,
                            commentListState = commentListState,
                        )
                        viewModel.cancelRelatedPreload()
                        sharedDanmakuManager.clearForVideoChange()
                        hasCommittedRelatedVideoNavigation = true
                        presentationState.markNavigatingToVideo()
                        miniPlayerManager?.isNavigatingToVideo = true
                        viewModel.capturePlaybackIntentBeforeRelatedNavigation(currentBvid, playbackTargetCid)
                        markSecondaryNavigationLeave(expectedBvid = parentBvid)
                    }
                    onVideoClick(targetBvid, navOptions, commit)
                }
                Unit
            }
        }
    }

    LaunchedEffect(
        hasCommittedRelatedVideoNavigation,
        isVisible,
        relatedParentUiSnapshot,
        videoCardDepthBackgroundState,
        transitionEnterDurationMillis,
    ) {
        if (!hasCommittedRelatedVideoNavigation) return@LaunchedEffect
        if (!isVisible) {
            // Restore while the child fully covers this parent. The next back preview therefore
            // starts from the click-time list geometry instead of revealing a reset live layout
            // underneath the retained navigation snapshot.
            if (!relatedParentWasCovered) {
                relatedParentUiSnapshot?.let { parentUi ->
                    presentationState.selectTab(parentUi.selectedTabIndex)
                    restoreVideoDetailParentUiSnapshot(
                        snapshot = parentUi,
                        introListState = introListState,
                        commentListState = commentListState,
                        pagerState = videoContentPagerState,
                        videos = (uiState as? VideoPlaybackUiState.Success)?.related.orEmpty(),
                    )
                }
            }
            relatedParentWasCovered = true
            relatedParentUiSnapshot?.anchor?.let { anchor ->
                followCoveredRelatedRow(anchor, introListState) {
                    (uiStateHandle.value as? VideoPlaybackUiState.Success)?.related.orEmpty()
                }
            }
            return@LaunchedEffect
        }
        if (!relatedParentWasCovered) {
            // 极快返回时父页可能未经历不可见帧，收回已提交的导航状态。
            kotlinx.coroutines.delay(transitionEnterDurationMillis.coerceAtLeast(0).toLong() + 96L)
            if (isVisible && !relatedParentWasCovered) {
                viewModel.playbackReturnState.resume(PlaybackPauseOwner.NAVIGATION)
                hasCommittedRelatedVideoNavigation = false
                relatedParentUiSnapshot = null
            }
            return@LaunchedEffect
        }

        // 返回预览可以先于容器落位变为可见。交接完成前保持点击时的折叠规则。
        snapshotFlow {
            canReleaseRelatedVideoNavigation(
                navigationRunning = relatedParentUiSnapshot?.pausedForCollapse != null &&
                    latestEntryTransition.value?.isRunning == true,
                phase = videoCardDepthBackgroundState.phaseProvider(),
                gestureInProgress = videoCardDepthBackgroundState.isReturnGestureInProgressProvider(),
                gestureRestoreInProgress = videoCardDepthBackgroundState.isGestureRestoreInProgressProvider(),
            )
        }.first { it }

        // Let the already-restored parent produce one live frame before reactivating its player.
        withFrameNanos { }
        if (isVisible) {
            hasCommittedRelatedVideoNavigation = false
            relatedParentWasCovered = false
            relatedParentUiSnapshot = null
        }
    }

    var lastRouteTarget by remember { mutableStateOf(bvid to cid) }
    LaunchedEffect(bvid, cid) {
        com.android.purebilibili.core.util.Logger.d(
            "VideoDetailScreen",
            "SUB_DBG screen entry args: bvid=$bvid, cid=$cid"
        )
        val previousTarget = lastRouteTarget
        if (previousTarget.first != bvid || (cid > 0L && previousTarget.second != cid)) {
            lastRouteTarget = bvid to cid
            selectedSwitch = null
            viewModel.clearPlayerAdvance()
            pendingInPageSwitchCoverUrl = coverUrl
            miniPlayerManager?.isNavigatingToVideo = false
            commentViewModel.closeSubReply()
            sharedDanmakuManager.clearForVideoChange()
            presentationState.switchVideo(bvid, cid)
            viewModel.loadVideo(
                bvid = bvid,
                cid = cid,
                autoPlay = true,
                fallbackResumePositionMs = resumePositionMsFromRoute.coerceAtLeast(0L),
                allowResumeSuggestion = true,
            )
            launch {
                runCatching { introListState.scrollToItem(0) }
                runCatching { commentListState.scrollToItem(0) }
            }
        }
    }

    val openCommentUrl: (String) -> Unit = openCommentUrl@{ rawUrl ->
        val url = rawUrl.trim()
        if (url.isEmpty()) return@openCommentUrl
        if (onOpenBilibiliLink != null) {
            onOpenBilibiliLink(url)
            return@openCommentUrl
        }

        when (val target = resolveCommentUrlNavigationTarget(url)) {
            is CommentUrlNavigationTarget.Video -> {
                navigateToRelatedVideo(target.videoId, null)
                return@openCommentUrl
            }

            is CommentUrlNavigationTarget.Search -> {
                navigateToSearchKeywordFromVideo(target.keyword)
                return@openCommentUrl
            }

            is CommentUrlNavigationTarget.Space -> {
                navigateToUserSpaceFromVideo(target.mid)
                return@openCommentUrl
            }

            null -> Unit
        }

        runCatching { uriHandler.openUri(url) }
    }

    // 进场以动画为主：导航/shell morph 期间不挂载手机正文等重型内容。
    // loadVideo 立即发起按需网络请求，媒体 prepare 才等待 entryTransitionFinished。
    val entryMotionState = rememberVideoDetailEntryMotionState(
        transitionEnabled = transitionEnabled,
        deferVideoDetailEntryContent = deferVideoDetailEntryContent,
        entryNavigationTransitionScope = entryNavigationTransitionScope,
        entryTransitionFinished = entryTransitionFinished,
        entryPhaseDurationMillis = motionSpec.entryPhaseDurationMillis,
        entryHeroDriver = entryHeroDriver,
    )
    val navigationOwnsContentEntrance = entryMotionState.navigationOwnsContentEntrance
    val localEntryMotionEnabled = entryMotionState.localEntryMotionEnabled
    val navigationOwnsEntryMotion = entryMotionState.navigationOwnsEntryMotion
    val isTransitionFinished = entryMotionState.isTransitionFinished
    val entryVisualProgress = entryMotionState.entryVisualProgress

    //  监听评论状态
    val commentStateHandle = commentViewModel.commentState.collectAsStateWithLifecycle()
    VideoCommentScrollPositionEffects(commentStateHandle, commentListState, landscapeCommentListState)
    val subReplyStateHandle = commentViewModel.subReplyState.collectAsStateWithLifecycle()
    val subReplyVisibleState = remember(subReplyStateHandle) {
        derivedStateOf { subReplyStateHandle.value.visible }
    }
    val subReplyVisible by subReplyVisibleState
    val subReplyLoading by remember(subReplyStateHandle) {
        derivedStateOf { subReplyStateHandle.value.isLoading }
    }
    var subReplyCoveredBlurProgress by remember { mutableFloatStateOf(0f) }
    // 楼中楼是正文的兄弟覆盖层，必须显式复用播放器滚动连接；其他弹层不参与。
    var commentThreadPlayerScrollConnection by remember {
        mutableStateOf<NestedScrollConnection?>(null)
    }

    VideoDetailRouteCommentEffect(
        rootReplyId = openCommentRootRpidFromRoute,
        targetReplyId = openCommentTargetRpidFromRoute,
        handled = hasHandledCommentRootFromRoute,
        commentState = commentStateHandle,
        subReplyState = subReplyStateHandle,
        onOpenReply = commentViewModel::openSubReply,
        onOpenReplyFromRoute = commentViewModel::openSubReplyFromRoute,
        onHandled = { hasHandledCommentRootFromRoute = true },
    )
    val detailSettingsState = rememberVideoDetailSettingsAndOverlayState(
        context = context,
        lifecycle = lifecycleOwner.lifecycle,
        viewModel = viewModel,
        commentViewModel = commentViewModel,
        aid = detailContentState?.info?.aid,
    )

    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isFullscreenPlayerLocked = AppScreenshotGestureBlockState.fullscreenPlayerLocked

    val interactiveChoicePanelHandle = viewModel.interactiveChoicePanel.collectAsStateWithLifecycle()

    val immersiveVideoPageStatusBar by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getHideVideoPageStatusBar(context)
    }.collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.store.SettingsManager
                .getHideVideoPageStatusBarSync(context),
            lifecycle = lifecycleOwner.lifecycle
        )
    val landscapeBackShowsCommentsState = remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getLandscapeBackShowsComments(context)
    }.collectAsStateWithLifecycle(initialValue = false, lifecycle = lifecycleOwner.lifecycle)
    val activity = remember { context.findActivity() }
    val isActivityInMultiWindowMode = activity?.let {
        isActivityInMultiWindowOrFloatingMode(
            activity = it,
            displayContext = displayContext,
        )
    } ?: displayContext.isInMultiWindowMode

    // 🔧 [修复] 追踪用户是否主动请求全屏（点击全屏按钮）
    // 使用 rememberSaveable 确保状态在横竖屏切换时保持
    // 系统小窗 / 分屏也是普通详情入口；窗口模式不代表用户请求了全屏。
    // 按详情路由会话（bvid）保存手动全屏意图：同页切集（下一集 / 合集 / 队列）仍属于同一次
    // 全屏观看，意图必须跨 currentBvid 变化保留——否则方向请求会从「手动全屏」回落到
    // SCREEN_ORIENTATION_USER，被系统/重力转回竖屏，表现为播放中「退出全屏」。
    // push 到新详情才按入口意图重新初始化；普通入口保持非全屏。
    // 路由全屏意图只作为本次详情的初值；实际方向统一由下方策略按目标视频决定。
    // 不在入场时额外请求横屏，避免竖屏目标先横转、再被目标方向纠正。
    val fullscreenRequestState = rememberSaveable(bvid) {
        mutableStateOf(
            if (startInFullscreen) VideoDetailFullscreenRequest.Default
            else VideoDetailFullscreenRequest.None
        )
    }
    var fullscreenRequest by fullscreenRequestState
    val userRequestedFullscreen = fullscreenRequest != VideoDetailFullscreenRequest.None
    val manualPortraitHoldActiveState = rememberSaveable { mutableStateOf(false) }
    var manualPortraitHoldActive by manualPortraitHoldActiveState
    val preserveCurrentFrameOnFullscreenChangeState = remember { mutableStateOf(false) }
    val preserveCurrentFrameOnFullscreenChange by preserveCurrentFrameOnFullscreenChangeState
    val pendingFullscreenPositionRestoreMs = remember(currentBvid, playbackTargetCid) {
        mutableLongStateOf(-1L)
    }
    val playerWindowOrientationPolicy = remember(displayContext) {
        com.android.purebilibili.core.util.resolvePlayerWindowOrientationPolicy(displayContext)
    }
    val usesInWindowFullscreen = playerWindowOrientationPolicy.usesInWindowFullscreen

    // 📐 全屏模式逻辑：
    // - 紧凑窗口：横放时自动进入全屏
    // - 平板/展开态折叠屏：旋转时保留分栏，仅用户主动切换全屏
    val fullscreenMode by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getFullscreenMode(context)
    }.collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.store.FullscreenMode.AUTO,
            lifecycle = lifecycleOwner.lifecycle
        )
    val prefersManualFullscreenMode = fullscreenMode == com.android.purebilibili.core.store.FullscreenMode.NONE ||
        fullscreenMode == com.android.purebilibili.core.store.FullscreenMode.VERTICAL
    val playerPresentation = remember(
        displayContext,
        isLandscape,
        userRequestedFullscreen,
        prefersManualFullscreenMode,
        isActivityInMultiWindowMode,
        horizontalAdaptationEnabled.value,
        appOrientationPolicy,
    ) {
        com.android.purebilibili.core.util.resolvePlayerPresentationPolicy(
            displayContext = displayContext,
            isLandscape = isLandscape,
            userFullscreenIntent = userRequestedFullscreen,
            prefersManualFullscreen = prefersManualFullscreenMode,
            isInMultiWindowMode = isActivityInMultiWindowMode,
            horizontalAdaptationEnabled = horizontalAdaptationEnabled.value,
            appOrientationPolicy = appOrientationPolicy,
        )
    }
    // 继承全屏时按新视频重新选方向。播放器实际解码尺寸优先于接口 dimension，接口优先于路由软提示。
    // 连播只推进播放器，保留详情路由、播放器实例与返回锚点。
    val advance by viewModel.playerAdvance.collectAsStateWithLifecycle()
    val outputSwitch = resolvePlayerOutputTarget(currentBvid, playbackTargetCid, advance, selectedSwitch)
    val outputBvid = outputSwitch.bvid
    val outputInfo = (uiState as? VideoPlaybackUiState.Success)?.info
        ?.takeIf { it.bvid == outputBvid }
    val outputRequestCid = outputSwitch.cid
    val outputCid = outputInfo?.cid?.takeIf { it > 0L } ?: outputRequestCid
    val decodedPlayerVerticalState = remember(outputBvid, outputCid) {
        mutableStateOf<Boolean?>(null)
    }
    val activeVideoDimension = resolveActiveVideoDimension(
        info = outputInfo ?: detailState.info?.takeIf { it.bvid == outputBvid },
        targetCid = outputCid,
    )
    val knownVerticalVideo = resolveKnownVerticalVideo(
        decodedPlayerVertical = decodedPlayerVerticalState.value,
        apiDimension = activeVideoDimension,
        isRouteInitialVideo = outputBvid == bvid,
        initialVerticalFromRoute = initialVerticalFromRoute,
    )
    val singleVideoPortraitFullscreen = playerPresentation.isOrientationDriven &&
        userRequestedFullscreen && fullscreenMode == FullscreenMode.AUTO &&
        (knownVerticalVideo ?: (fullscreenRequest == VideoDetailFullscreenRequest.SingleVideoPortrait))
    val isOrientationDrivenFullscreen = playerPresentation.isOrientationDriven && !singleVideoPortraitFullscreen
    val orientationPolicyDevice = isOrientationDrivenFullscreen
    val isFullscreenMode = resolveVideoDetailFullscreenMode(
        isOrientationDrivenFullscreen = isOrientationDrivenFullscreen,
        isLandscape = isLandscape,
        userRequestedFullscreen = userRequestedFullscreen,
        isInMultiWindowMode = isActivityInMultiWindowMode,
        manualPortraitHoldActive = manualPortraitHoldActive,
        isPortraitFullscreen = isPortraitFullscreen,
    )

    LaunchedEffect(isLandscape, isFullscreenMode, isPortraitFullscreen, singleVideoPortraitFullscreen) {
        relatedNavSwitchAxis.value = com.android.purebilibili.feature.video.ui.section.resolvePlayerMediaSwitchAxis(
            isLandscapeWindow = isLandscape,
            isFullscreen = isFullscreenMode,
            isPortraitFullscreen = isPortraitFullscreen || singleVideoPortraitFullscreen,
        )
    }

    VideoDetailFullscreenWindowEffects(
        activity = activity,
        displayContext = displayContext,
        appOrientationPolicy = appOrientationPolicy,
        usesInWindowFullscreen = usesInWindowFullscreen,
        orientationRequestsAllowed = orientationRequestsAllowed,
        appWindowAdaptiveInfo = appWindowAdaptiveInfo,
        playerPresentation = playerPresentation,
        isFullscreenMode = isFullscreenMode,
        relatedNavStartInFullscreen = relatedNavStartInFullscreen,
        manualPortraitHoldActiveState = manualPortraitHoldActiveState,
    )

    val landscapeCommentContent = (uiState as? VideoPlaybackUiState.Success)?.takeIf {
        shouldProvideFullscreenCommentPanel(
            isFullscreenMode = isFullscreenMode,
            isPipMode = isPipMode,
            isPortraitFullscreen = isPortraitFullscreen,
        )
    }
    val canShowLandscapeComments = landscapeCommentContent != null
    LaunchedEffect(canShowLandscapeComments) {
        if (!canShowLandscapeComments) landscapeCommentPanelVisible = false
    }
    // The navigation rail may retain its slot for card return geometry, but immersive playback
    // must receive the entire window. Pair the route-owned request with disposal cleanup.
    val isImmersivePlayback = isFullscreenMode || isPortraitFullscreen || isPipMode

    // 玻璃、MD3 和 Miuix 的普通内联详情共用布局交接，不改变各自布局参数。
    // 其余入口沿用帧边界。请求独立发布详情元数据，首轮布局无需等待起播或缓冲。
    val awaitInlineEntryLayout = navigationOwnsEntryMotion && !useTabletLayout && !isLandscape &&
        !isImmersivePlayback && !directPortraitEntryFromRoute && !startAudioFromRoute &&
        uiState !is VideoPlaybackUiState.Error
    val entryBodyPlaced = remember { mutableStateOf(false) }
    val entryPlayerPlaced = remember { mutableStateOf(false) }
    val detailEntryCover = com.android.purebilibili.feature.video.LocalVideoDetailEntryCover.current
    val playerEntryMediaReady = remember(detailEntryCover, presentationState.currentBvidState) {
        {
            detailEntryCover?.takeIf { it.bvid == presentationState.currentBvidState.value }
                ?.playerMediaReady ?: true
        }
    }
    val entryWorkPhase = rememberVideoDetailEntryWorkPhase(
        staggerWork = deferVideoDetailEntryContent,
        contentReady = isTransitionFinished,
        isVisible = isVisible,
        bodyPlaced = entryBodyPlaced.takeIf { awaitInlineEntryLayout },
        playerPlaced = entryPlayerPlaced.takeIf { awaitInlineEntryLayout },
    )
    val entryPlaybackReady = isVideoDetailEntryPlaybackReady(
        reuseFromMiniPlayerAtEntry = reuseFromMiniPlayerAtEntry,
        entryTransitionFinished = entryTransitionFinished,
        entryWorkPhase = entryWorkPhase,
    )
    val entryRelatedReady = entryWorkPhase == VideoDetailEntryWorkPhase.Related
    val entryCommentsReady = entryTransitionFinished && entryWorkPhase >= VideoDetailEntryWorkPhase.Comments
    ReleaseVideoCardCaptureAfterEntryWork(
        enabled = transitionEnabled,
        bvid = bvid,
        sourceRoute = sourceRouteForSharedElement,
        ready = isTransitionFinished && detailContentState != null && entryRelatedReady,
        isVisible = isVisible,
    )

    val latestOnImmersivePlaybackChangedState = rememberUpdatedState(onImmersivePlaybackChanged)
    VideoDetailFullscreenLifecycleEffects(
        isImmersivePlayback = isImmersivePlayback,
        latestOnImmersivePlaybackChangedState = latestOnImmersivePlaybackChangedState,
        isFullscreenMode = isFullscreenMode,
        userRequestedFullscreen = userRequestedFullscreen,
        isOrientationDrivenFullscreen = isOrientationDrivenFullscreen,
        knownVerticalVideo = knownVerticalVideo,
        fullscreenRequestState = fullscreenRequestState,
        preserveCurrentFrameOnFullscreenChangeState = preserveCurrentFrameOnFullscreenChangeState,
    )

    VideoDetailPipModeEffects(
        presentationState = presentationState,
        isInPipMode = isInPipMode,
        subReplyVisibleState = subReplyVisibleState,
        onCloseSubReply = commentViewModel::closeSubReply,
    )

    val openFavoriteFolders: (VideoFavoriteEntryPoint, Boolean) -> Unit = { entryPoint, isLongPress ->
        when (
            resolveVideoFavoriteAction(
                entryPoint = entryPoint,
                isLongPress = isLongPress,
                quickSaveDefaultFolder = favoriteQuickSaveDefaultFolderState.value,
            )
        ) {
            VideoFavoriteAction.ToggleFavorite -> quickSaveFavorite()
            VideoFavoriteAction.OpenFavoriteFolders -> viewModel.showFavoriteFolderDialog()
        }
    }

    val playerHandlesAndQueue = rememberVideoDetailPlayerHandlesAndQueueState(
        context = context,
        lifecycle = lifecycleOwner.lifecycle,
        viewModel = viewModel,
        currentBvid = currentBvid,
    )
    val videoPlayerBounds = playerHandlesAndQueue.videoPlayerBounds
    val showExternalPlaylistQueueSheetState = rememberSaveable { mutableStateOf(false) }
    val externalPlaylistQueueSheetPresentation = remember {
        resolveExternalPlaylistQueueSheetPresentation(requireRealtimeHaze = true)
    }

    VideoDetailExternalQueueVisibilityEffect(
        playerHandlesAndQueue = playerHandlesAndQueue,
        showExternalPlaylistQueueSheetState = showExternalPlaylistQueueSheetState,
    )

    LaunchedEffect(startAudioFromRoute, hasAutoEnteredAudioMode, uiState) {
        if (shouldAutoEnterAudioModeFromRoute(
                startAudioFromRoute = startAudioFromRoute,
                hasAutoEnteredAudioMode = hasAutoEnteredAudioMode,
                isVideoLoadSuccess = uiState is VideoPlaybackUiState.Success
            )
        ) {
            hasAutoEnteredAudioMode = true
            presentationState.markNavigatingToAudioMode()
            viewModel.setAudioMode(true)
            onNavigateToAudioMode()
        }
    }

    //  用于跟踪组件是否正在退出，防止 SideEffect 覆盖恢复操作
    val isScreenActiveState = rememberSaveable(currentBvid) { mutableStateOf(true) }
    var isScreenActive by isScreenActiveState

    val systemBarsBackup = rememberVideoDetailSystemBarsBackupState(activity = activity)
    val window = systemBarsBackup.window
    var entryRequestedOrientation by systemBarsBackup.entryRequestedOrientationState
    val insetsController = systemBarsBackup.insetsController
    var originalSystemBarsSnapshot by systemBarsBackup.originalSystemBarsSnapshotState
    val hideGlobalStatusBar = systemBarsBackup.hideGlobalStatusBar
    val restoreStatusBar = systemBarsBackup.restoreStatusBar

    //  [修复] 包装的 onBack，在导航之前立即恢复状态栏并通知小窗管理器
    val miniPlayerMotion = com.android.purebilibili.feature.video.ui.overlay.LocalVideoMiniPlayerMotion.current
    val latestOnBack by rememberUpdatedState(onBack)
    val latestOnHomeClick by rememberUpdatedState(onHomeClick)
    val latestOnMarkReturningFromDetail by rememberUpdatedState(onMarkReturningFromDetail)
    val topBarActionHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    val pendingTopBarActionRunnableState = remember { mutableStateOf<Runnable?>(null) }
    var pendingTopBarActionRunnable by pendingTopBarActionRunnableState
    val isActuallyLeavingState = rememberSaveable(currentBvid) { mutableStateOf(false) }
    var isActuallyLeaving by isActuallyLeavingState
    val forceCoverOnlyOnReturnState = remember { mutableStateOf(false) }
    var forceCoverOnlyOnReturn by forceCoverOnlyOnReturnState
    val systemBarsReapplyGenerationState = remember(currentBvid) { mutableIntStateOf(0) }
    var systemBarsReapplyGeneration by systemBarsReapplyGenerationState
    val transitionState = rememberVideoDetailTransitionState(
        bvid = bvid,
        sourceRoute = sourceRouteForSharedElement,
        transitionEnabled = transitionEnabled,
        keepLoadedContentForBackPreview = keepLoadedContentForBackPreview,
        motionSpec = homeSharedTransitionMotionSpec,
        routeSheetMotion = routeSheetMotion,
    )
    val rootAnimatedVisibilityScope = transitionState.animatedVisibilityScope
    val rootSharedTransitionScope = transitionState.sharedTransitionScope
    val entryOwnsMiuixCardTransition = transitionState.entryOwnsMiuixCardTransition
    val isExitTransitionInProgress = transitionState.isExitTransitionInProgress
    val detailShellSharedBoundsEnabled = transitionState.detailShellSharedBoundsEnabled
    val detailChildTransitionEnabled = transitionState.detailChildTransitionEnabled &&
        !navigationOwnsContentEntrance
    val coverSharedBoundsActive = transitionState.coverSharedBoundsActive
    val sharedBoundsActive = transitionState.sharedBoundsActive
    val routeSheetFrameProvider = transitionState.routeSheetFrameProvider
    val detailShellShape = remember(sharedTransitionSourceCornerDp) {
        RoundedCornerShape(sharedTransitionSourceCornerDp.dp)
    }
    LaunchedEffect(isNavigatingToVideo, homeSharedTransitionMotionSpec.durationMillis, scopedHeroDriver) {
        if (!isNavigatingToVideo) return@LaunchedEffect
        // 进场 morph 结束后恢复父壳，避免长期禁用导致再回列表时丢 shell。
        if (scopedHeroDriver.enabled) {
            snapshotFlow {
                videoCardDepthBackgroundState.phaseProvider() == VideoCardTransitionBackgroundPhase.IDLE ||
                    (videoCardDepthBackgroundState.phaseProvider() == VideoCardTransitionBackgroundPhase.HELD &&
                        !videoCardDepthBackgroundState.isGestureRestoreInProgressProvider() &&
                        !scopedHeroDriver.isGestureInProgressProvider() && scopedHeroDriver.progressProvider() >= .999f)
            }.first { it }
        } else {
            kotlinx.coroutines.delay(homeSharedTransitionMotionSpec.durationMillis.toLong() + 48L)
        }
        if (isNavigatingToVideo) {
            presentationState.clearNavigatingToVideo()
        }
    }
    val detailShellModifier = Modifier
    val coverTakeoverBeforeBackDelayMillis = remember {
        resolveCoverTakeoverDelayBeforeBackNavigationMillis()
    }
    val isSessionReturningToCard = shouldConsumeMiuixReturnSessionForVideoDetailEntry(
        entryOwnsMiuixCardTransition = entryOwnsMiuixCardTransition,
        isReturningFromDetail = isReturningFromDetail,
        transitionEnabled = transitionEnabled,
        sharedBoundsActive = sharedBoundsActive,
        keepLoadedContentForBackPreview = keepLoadedContentForBackPreview,
        hasCommittedRelatedVideoNavigation = hasCommittedRelatedVideoNavigation,
    )
    val isCommittedCardReturn = shouldTreatVideoDetailCardReturnAsCommitted(
        isActuallyLeaving = isActuallyLeaving,
        isSessionReturningToCard = isSessionReturningToCard,
    )
    // 仅当详情页自身正在回收到来源卡片时进入离开态。预测手势尚未提交时保持正文完整，
    // 由导航层冻结当前帧；取消返回后直接恢复原内容。
    val isCardReturnExitInProgress = shouldTreatVideoDetailCardExitAsReturning(
        isExitTransitionInProgress = isExitTransitionInProgress,
        sharedBoundsActive = sharedBoundsActive,
        keepLoadedContentForBackPreview = keepLoadedContentForBackPreview,
        // Nested detail entries keep their own AnimatedVisibility scope. The retained parent can
        // therefore still report PostExit for one frame after the child is popped; only the entry
        // whose source route owns the active card session may interpret that as a card return.
        entryOwnsCardTransition = entryOwnsMiuixCardTransition,
        isCommittedCardReturn = isCommittedCardReturn,
    )
    val forceCoverOnlyForReturn = resolveForceCoverOnlyForReturn(
        forceCoverOnlyOnReturn = forceCoverOnlyOnReturn,
        transitionEnabled = transitionEnabled,
        isCardReturnExitInProgress = isCardReturnExitInProgress
    )
    val useReturningVideoDetailVisualState = shouldUseReturningVideoDetailVisualState(
        forceCoverOnlyForReturn = forceCoverOnlyForReturn,
        isCardReturnExitInProgress = isCardReturnExitInProgress,
        isSessionReturningToCard = isSessionReturningToCard,
    )
    val residentCoverState = rememberVideoDetailResidentCoverState(
        bvid = bvid,
        sourceRouteForSharedElement = sourceRouteForSharedElement,
        coverUrl = coverUrl,
        uiState = uiState,
        entryOwnsMiuixCardTransition = entryOwnsMiuixCardTransition,
        isCommittedCardReturn = isCommittedCardReturn,
        videoCardDepthBackgroundState = videoCardDepthBackgroundState,
    )
    val miuixVisualAssetsActive = residentCoverState.miuixVisualAssetsActive
    val residentCoverSource = residentCoverState.residentCoverSource
    val hasResidentReturnCover = residentCoverState.hasResidentReturnCover
    var hasDecodedResidentReturnCover by residentCoverState.hasDecodedResidentReturnCoverState
    val detailContentReadyForLiveReturnMorph = residentCoverState.detailContentReadyForLiveReturnMorph
    // liveReturnMorph / ownership 依赖 player 首帧，见 playerState 定义之后。

    val nowPlayingReturnMotionAllowed by rememberUpdatedState(
        com.android.purebilibili.core.ui.transition.LocalVideoCardSourceTrackingEnabled.current &&
            com.android.purebilibili.core.ui.LocalAppThemeConfig.current.uiEntranceAnimationEnabled &&
            isVisible && !isInPipMode,
    )
    val handleTopBarAction = remember(
        miniPlayerManager,
        currentBvid,
        coverTakeoverBeforeBackDelayMillis,
        topBarActionHandler,
        detailShellSharedBoundsEnabled,
        activity,
        miniPlayerMotion,
    ) {
        action@{ action: VideoDetailTopBarAction ->
            if (isActuallyLeaving) return@action
            // 系统窗口回卡保留当前视口、播放帧和系统栏，关闭后的播放清理由窗口负责。
            // 仅根详情使用此路径；详情内部导航仍由页面共享转场处理。
            if ((activity as? com.android.purebilibili.feature.video.VideoActivity)
                    ?.usesOfficialCardReturnAtRoot == true
            ) {
                when (action) {
                    VideoDetailTopBarAction.BACK -> latestOnBack()
                    VideoDetailTopBarAction.HOME -> latestOnHomeClick()
                }
                return@action
            }
            val exitExpectedBvid = activePlaybackIdentityRef.bvid
            if (miniPlayerMotion != null && miniPlayerManager != null &&
                (miniPlayerManager.shouldShowInAppMiniPlayer() ||
                    (nowPlayingReturnMotionAllowed &&
                        miniPlayerManager.canPrepareAudioNowPlayingForNavigationExit(exitExpectedBvid)))
            ) {
                // 由导航统一确认小窗或播放条的落点，取帧前保留当前播放器。
                when (action) {
                    VideoDetailTopBarAction.BACK -> latestOnBack()
                    VideoDetailTopBarAction.HOME -> latestOnHomeClick()
                }
                return@action
            }
            isActuallyLeaving = true // 标记确实是用户通过点击或返回键离开
            isScreenActive = false  // 标记页面正在退出
            latestOnMarkReturningFromDetail()
            // 🎯 通知小窗管理器这是用户主动导航离开。
            // 有 shell sharedBounds 时延后停播，避免一镜到底落位前 surface 被掐掉。
            miniPlayerManager?.markLeavingByNavigation(
                expectedBvid = exitExpectedBvid,
                deferPlaybackStop = shouldDeferPlaybackStopForSharedLiveReturn(
                    cardTransitionEnabled = detailShellSharedBoundsEnabled,
                    hasSourceRoute = true,
                ),
            )

            restoreStatusBar() // 立即恢复状态栏（动画开始前）
            pendingTopBarActionRunnable?.let(topBarActionHandler::removeCallbacks)
            val navigationRunnable = Runnable {
                pendingTopBarActionRunnable = null
                when (action) {
                    VideoDetailTopBarAction.BACK -> latestOnBack()
                    VideoDetailTopBarAction.HOME -> latestOnHomeClick()
                }
            }
            pendingTopBarActionRunnable = navigationRunnable
            if (coverTakeoverBeforeBackDelayMillis > 0L) {
                topBarActionHandler.postDelayed(navigationRunnable, coverTakeoverBeforeBackDelayMillis)
            } else {
                navigationRunnable.run()
            }
        }
    }
    val handleBack = remember(handleTopBarAction) {
        {
            handleTopBarAction(resolveVideoDetailTopBarAction(isHomeButton = false))
        }
    }

    VideoDetailReturnLifecycleEffects(
        currentBvid = currentBvid,
        lifecycleOwner = lifecycleOwner,
        isExitTransitionInProgress = isExitTransitionInProgress,
        isActuallyLeaving = isActuallyLeaving,
        isCommittedCardReturn = isCommittedCardReturn,
        keepLoadedContentForBackPreview = keepLoadedContentForBackPreview,
        predictiveBackCancelRecoveryGeneration = predictiveBackCancelRecoveryGeneration,
        isReturningFromDetail = isReturningFromDetail,
        onClearReturningFromDetail = onClearReturningFromDetail,
        restoreStatusBar = restoreStatusBar,
        topBarActionHandler = topBarActionHandler,
        pendingTopBarActionRunnableState = pendingTopBarActionRunnableState,
        isScreenActiveState = isScreenActiveState,
        forceCoverOnlyOnReturnState = forceCoverOnlyOnReturnState,
        systemBarsReapplyGenerationState = systemBarsReapplyGenerationState,
    )

    // 🔄 自动横竖屏：紧凑窗口驱动全屏，大屏只自适应旋转并保留分栏。
    val autoRotateEnabled by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getAutoRotateEnabled(context)
    }.collectAsStateWithLifecycle(
            initialValue = remember(context) {
                com.android.purebilibili.core.store.SettingsManager.isAutoRotateEnabledSync(context)
            },
            lifecycle = lifecycleOwner.lifecycle
        )
    val rotationSensitivityState = remember(context) {
        com.android.purebilibili.core.store.ContentDisplayPreferences.rotationSensitivity(context)
    }.collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.util.PlayerRotationSensitivity.STANDARD)
    // 横屏保持：自动进入横屏后不随倾回竖屏退出全屏，仅手动退出。
    val landscapeHoldEnabledState = remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getLandscapeHoldEnabled(context)
    }.collectAsStateWithLifecycle(
            initialValue = false,
            lifecycle = lifecycleOwner.lifecycle
        )
    val systemAutoRotateEnabled by rememberSystemAutoRotateEnabled(context)
    // The app switch explicitly opts into sensor rotation, independently of the system lock.
    val sensorAutoRotateEnabled = com.android.purebilibili.core.util.resolveEffectiveAutoRotateSensorEnabled(
        autoRotateEnabled = autoRotateEnabled,
        appOrientationPolicy = appOrientationPolicy,
    )

    VideoDetailDisposeCleanupEffect(
        context = context,
        activity = activity,
        window = window,
        miniPlayerManager = miniPlayerManager,
        entryRequestedOrientation = entryRequestedOrientation,
        restoreStatusBar = restoreStatusBar,
        isNavigatingToAudioModeProvider = { isNavigatingToAudioMode },
        isNavigatingToMiniModeProvider = { isNavigatingToMiniMode },
        isNavigatingToVideoProvider = { isNavigatingToVideo },
        preserveLandscapeOnNavigationBackProvider = { preserveLandscapeOnNavigationBack },
        onClearPendingTopBarAction = {
            pendingTopBarActionRunnable?.let(topBarActionHandler::removeCallbacks)
            pendingTopBarActionRunnable = null
            isScreenActive = false
        },
        onMarkReturningFromDetail = onMarkReturningFromDetail,
        onClearReturningFromDetail = onClearReturningFromDetail,
    )

    val playbackEventState = rememberVideoDetailPlaybackEventState(currentBvid)
    VideoDetailPlaybackEventEffects(
        context = context,
        viewModel = viewModel,
        state = playbackEventState,
        isPortraitFullscreen = isPortraitFullscreen,
        isPageVisible = isVisible && !isPipMode,
    )
    val danmakuManager = playbackEventState.danmakuManager

    // 按钮语义与自动进入 PiP 共用同一份入口策略，避免模式切换后两处结论不一致。
    val pipEntryAction = LocalPlayerPipEntryAction.current
    val pipModeEnabled = pipEntryAction == PlayerPipEntryAction.SystemPip
    // Card entrance motion is independent of action feedback (and defaults off).
    val isReducedActionMotion = com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion()

    // Only the visible detail owns activity PiP parameters. Covered pages must not
    // disable the current mini/audio session when their player pauses or disposes.
    if (isVisible && miniPlayerManager?.isMiniMode != true && !isNavigatingToAudioMode) {
        VideoDetailPipParamsEffect(
            context = context,
            activity = activity,
            playerBoundsProvider = { videoPlayerBounds.value },
            pipModeEnabled = pipModeEnabled,
            player = miniPlayerManager?.player,
        )
    }

    // 📱 [修复] 提升竖屏全屏状态到 Screen 级别，防止 VideoPlayerState 重建时状态丢失
    val portraitSyncState = rememberVideoDetailPortraitSyncState(
        currentBvid = currentBvid,
        playbackTargetCid = playbackTargetCid,
        directPortraitEntryFromRoute = directPortraitEntryFromRoute,
        isPortraitFullscreen = isPortraitFullscreen,
        isPlaybackSessionActive = isPlaybackSessionActive,
        sharedBoundsActive = sharedBoundsActive,
        isExitTransitionInProgress = isExitTransitionInProgress,
    )
    val useSharedPortraitPlayer = portraitSyncState.useSharedPortraitPlayer
    val portraitPagerMotionSpec = portraitSyncState.portraitPagerMotionSpec
    val shouldAnimatePortraitPager = portraitSyncState.shouldAnimatePortraitPager
    val inlinePlayerAlpha = portraitSyncState.inlinePlayerAlpha
    val inlinePlayerScale = portraitSyncState.inlinePlayerScale
    var portraitSyncSnapshotBvid by portraitSyncState.portraitSyncSnapshotBvidState
    var portraitSyncSnapshotCid by portraitSyncState.portraitSyncSnapshotCidState
    var portraitSyncSnapshotPositionMs by portraitSyncState.portraitSyncSnapshotPositionMsState
    var hasPendingPortraitSync by portraitSyncState.hasPendingPortraitSyncState
    var hasDeferredPortraitRestoreAfterExternalNavigation by portraitSyncState.hasDeferredPortraitRestoreAfterExternalNavigationState
    var pendingMainReloadBvidAfterPortrait by portraitSyncState.pendingMainReloadBvidAfterPortraitState
    var portraitPendingSelectionBvid by portraitSyncState.portraitPendingSelectionBvidState
    val playbackSessionActiveForMorph = portraitSyncState.playbackSessionActiveForMorph
    val portraitExitFrame = portraitSyncState.portraitExitFrame
    val portraitTransitionHandoff = portraitSyncState.portraitTransitionHandoff
    val portraitFullscreenGeometry = portraitSyncState.portraitFullscreenGeometry
    val (effectivePlaybackBvid, effectivePlaybackCid) = com.android.purebilibili.feature.video.ui.pager
        .resolveVideoDetailEffectivePlaybackIdentity(
            currentBvid = currentBvid,
            currentCid = playbackTargetCid,
            isPortraitFullscreen = isPortraitFullscreen,
            useSharedPortraitPlayer = useSharedPortraitPlayer,
            portraitSnapshotBvid = portraitSyncSnapshotBvid,
            portraitSnapshotCid = portraitSyncSnapshotCid,
        )
    activePlaybackIdentityRef.bvid = effectivePlaybackBvid
    activePlaybackIdentityRef.cid = effectivePlaybackCid
    SideEffect { onPlaybackIdentityChanged(effectivePlaybackBvid, effectivePlaybackCid) }
    var isExitingPortraitToHome by remember { mutableStateOf(false) }
    // 详情页内容共享这些状态对象，Compose 生成的内容方法只捕获对象，
    // 避免把每个设置、播放器句柄和转场字段展开为独立的 DEX 参数。
    androidx.compose.runtime.CompositionLocalProvider(
        com.android.purebilibili.core.ui.LocalVisualWorkAllowed provides
            (com.android.purebilibili.core.ui.LocalVisualWorkAllowed.current && relatedParentUiSnapshot?.pausedForCollapse == null),
        com.android.purebilibili.feature.video.ui.section.LocalPortraitExitFrame provides portraitExitFrame,
        com.android.purebilibili.feature.video.ui.section.LocalPortraitTransitionHandoff provides portraitTransitionHandoff,
        com.android.purebilibili.feature.video.ui.components.LocalRelatedVideoNavigationAllowed provides relatedVideoNavigationAllowedProvider,
        com.android.purebilibili.feature.video.ui.components.LocalFavoriteFolderMenuAnchor provides favoriteFolderMenuAnchor,
        com.android.purebilibili.feature.share.LocalReplyShareContext provides replyShareContext,
    ) {
    // 初始化播放器状态
    val playerState = rememberVideoPlayerState(
        takePreparedPlayer = takePreparedPlayer,
        context = context,
        viewModel = viewModel,
        bvid = currentBvid,
        cid = playbackTargetCid,
        fallbackResumePositionMs = resumePositionMsFromRoute,
        linkStartPositionMs = linkStartPositionMs?.takeIf {
            currentBvid == bvid && (cid == 0L || playbackTargetCid == cid)
        },
        startPaused = isPortraitFullscreen && !useSharedPortraitPlayer,
        defaultAutoPlay = initialAutoPlayFromRoute?.takeIf {
            currentBvid == bvid && (cid == 0L || playbackTargetCid == cid)
        },
        entryTransitionFinished = entryPlaybackReady,
        // 请求可提前完成，但发布列表和播放队列应等播放器、评论的首轮工作错峰后再执行。
        relatedPublicationAllowed = entryTransitionFinished &&
            (entryRelatedReady || uiState is VideoPlaybackUiState.Error),
        playbackSessionActive = playbackSessionActiveForMorph,
    )
    VideoDetailFullscreenPositionRestore(
        player = playerState.player,
        currentBvid = currentBvid,
        playbackTargetCid = playbackTargetCid,
        isFullscreenMode = isFullscreenMode,
        pendingFullscreenPositionRestoreMs = pendingFullscreenPositionRestoreMs,
    )
    val detailKeepScreenOnEnabled = isVisible && isScreenActive && !isPortraitFullscreen
    VideoDetailKeepScreenOnEffect(
        window = window,
        player = playerState.player,
        enabled = detailKeepScreenOnEnabled,
    )
    val playbackFlags = rememberDetailPlaybackFlags(playerState.player)
    val isVideoPlaying = playbackFlags.playing
    LaunchedEffect(currentBvid, isVideoPlaying) {
        if (isVideoPlaying) {
            hasStartedCurrentVideoPlayback = true
        }
    }
    // Real first-frame state survives detail disposal while the mini player owns this media.
    val playerHasRenderedFirstFrame by playerState.hasRenderedFirstFrame.collectAsStateWithLifecycle(
        lifecycle = lifecycleOwner.lifecycle,
    )
    // 玻璃与原生共用：进度确认前的暂停预备帧不能揭开封面或作为返回画面。
    val hasRenderedFirstFrameForReturn = uiState is VideoPlaybackUiState.Success &&
        playerHasRenderedFirstFrame
    val entryFirstFrameReveal = rememberVideoDetailFirstFrameReveal(
        bvid = bvid,
        cid = cid,
        hasRenderedFirstFrame = hasRenderedFirstFrameForReturn,
        entryCover = detailEntryCover?.takeIf { it.bvid == currentBvid },
        playerMediaReady = playerEntryMediaReady,
        enabled = hasResidentReturnCover && autoPlayOnOpenEnabled &&
            (transitionEnabled || deferVideoDetailEntryContent),
    )
    // 全量 Success 但无首帧 / 强制封面 UI 时禁止 LIVE，避免黑壳缩回。
    val hasRenderableLiveFrameForReturn = shouldTreatLiveSurfaceRenderableForReturnMorph(
        hasRenderedFirstFrame = hasRenderedFirstFrameForReturn,
        forceCoverUi = forceCoverOnlyForReturn,
    )
    val returnPlaybackIntent = resolveVideoDetailReturnPlaybackIntent(
        entryPlaybackIntent = videoSharedPlaybackIntent,
        hasRenderableLiveFrame = hasRenderableLiveFrameForReturn,
    )
    val currentLandingState =
        com.android.purebilibili.core.ui.transition.LocalMiuixVideoCardTransitionState.current
    val effectiveSourceLayout = if (currentLandingState.enabled) {
        currentLandingState.sourceLayout
    } else {
        CardPositionManager.lastClickedVideoSourceLayout
    }
    val candidateReturnCoverOwnership = resolveVideoDetailReturnCoverOwnership(
        transitionEnabled = transitionEnabled,
        sharedBoundsActive = transitionState.sharedBoundsActive,
        keepLoadedContentForBackPreview = keepLoadedContentForBackPreview,
        playbackIntent = returnPlaybackIntent,
        detailContentReady = detailContentReadyForLiveReturnMorph,
        hasResidentCover = hasResidentReturnCover,
        hasRenderableLiveFrame = hasRenderableLiveFrameForReturn,
        liveSurfaceCardTransitionEnabled = liveSurfaceCardTransitionEnabled,
        sourceLayout = effectiveSourceLayout,
    )
    // 返回会话 ownership：可升 LIVE（保实时画面），禁止 LIVE 降级（防闪）。
    var lockedReturnCoverOwnership by remember(bvid) {
        mutableStateOf<com.android.purebilibili.core.ui.transition.VideoCardReturnCoverOwnership?>(null)
    }
    val isReturnCoverOwnershipSessionActive =
        useReturningVideoDetailVisualState || isCardReturnExitInProgress
    val (nextLockedReturnCoverOwnership, returnCoverOwnership) =
        resolveVideoDetailReturnSessionLockedOwnership(
            lockedOwnership = lockedReturnCoverOwnership,
            isReturnSessionActive = isReturnCoverOwnershipSessionActive,
            candidateOwnership = candidateReturnCoverOwnership,
        )
    SideEffect {
        if (lockedReturnCoverOwnership != nextLockedReturnCoverOwnership) {
            lockedReturnCoverOwnership = nextLockedReturnCoverOwnership
        }
        if (transitionState.entryOwnsMiuixCardTransition) {
            com.android.purebilibili.core.ui.transition.VideoCardTransitionDiagnostics
                .onOwnershipChanged(returnCoverOwnership, liveSurfaceCardTransitionEnabled)
        }
    }
    val liveReturnMorph = isLiveReturnMorphFromOwnership(returnCoverOwnership)
    // Android 15+ avoids the Android 14 SurfaceView/Compose interop recovery path.
    // Keep the existing surface type (including HDR); only the upper cover fades.
    val progressiveResidentCoverReturn = shouldUseProgressiveResidentCoverReturn(
        sdkInt = android.os.Build.VERSION.SDK_INT,
        ownsInlineCardTransition = transitionState.entryOwnsMiuixCardTransition && !useTabletLayout &&
            !isFullscreenMode && !isPortraitFullscreen,
        hasRenderedFirstFrame = hasRenderedFirstFrameForReturn,
        hasDecodedResidentCover = hasDecodedResidentReturnCover,
        liveReturnMorph = liveReturnMorph,
        forceCoverOnly = forceCoverOnlyOnReturn,
        reduceMotion = videoCardDepthBackgroundState.motionTierProvider() ==
            com.android.purebilibili.core.ui.adaptive.MotionTier.Reduced,
    )
    val useResidentCoverForCommittedReturn = shouldHandResidentCoverFromOwnership(
        ownership = returnCoverOwnership,
        useReturningVisualState = isCommittedCardReturn,
        hasResidentCover = hasResidentReturnCover,
    )
    // Progressive resident return keeps reveal state intact for cancellation. Older
    // SurfaceView paths still enter cover-only immediately to avoid surface leakage.
    val forceCoverOnlyForLiveSafeReturn = !progressiveResidentCoverReturn &&
        shouldForceCoverOnlyForReturnOwnership(
            ownership = returnCoverOwnership,
            useReturningVisualState = useReturningVideoDetailVisualState,
            forceCoverOnlyOnReturn = forceCoverOnlyForReturn,
            isCommittedCardReturn = isCommittedCardReturn,
        )
    val videoCardTransitionDensity = LocalDensity.current
    val videoCardDetailChromeAlphaProvider = remember(
        videoCardDepthBackgroundState,
        transitionState.entryOwnsMiuixCardTransition,
        isCommittedCardReturn,
        scopedHeroDriver.sourceLayout,
        scopedHeroDriver.sourceChromeSnapshot?.isNowPlayingBar,
    ) {
        {
            if (!transitionState.entryOwnsMiuixCardTransition) {
                1f
            } else {
                resolveVideoCardDetailChromeAlpha(
                    morphDepthProgress = videoCardDepthBackgroundState.progressProvider(),
                    phase = videoCardDepthBackgroundState.phaseProvider(),
                    isReturnGestureInProgress = isCommittedCardReturn && (
                        videoCardDepthBackgroundState.isReturnGestureInProgressProvider() ||
                            videoCardDepthBackgroundState.isGestureRestoreInProgressProvider()
                        ),
                    isCommittedCardReturn = isCommittedCardReturn,
                    sourceLayout = scopedHeroDriver.sourceLayout.takeUnless {
                        scopedHeroDriver.sourceChromeSnapshot?.isNowPlayingBar == true
                    },
                )
            }
        }
    }
    // The transparent corners of a wallpaper-backed card must reveal its source page
    // while the detail backing hands off to the frozen card pixels.
    val wallpaperCardBackingAlpha = videoCardDetailChromeAlphaProvider.takeIf {
        transitionState.entryOwnsMiuixCardTransition && scopedHeroDriver.enabled &&
            scopedHeroDriver.sourceChromeSnapshot?.hasWallpaperBackdrop == true
    }
    // Budget follows coarse return/restore flags, never frame-rate morph progress.
    // Ownership is the resolved strategy, even when a resident return has a decoded video frame.
    val returnSessionPhase = resolveVideoDetailReturnSessionPhase(
        isCommittedCardReturn = isCommittedCardReturn,
        isExitTransitionInProgress = isCardReturnExitInProgress,
        isReturnGestureInProgress = isCommittedCardReturn &&
            transitionState.entryOwnsMiuixCardTransition &&
            videoCardDepthBackgroundState.isReturnGestureInProgressProvider(),
        isGestureRestoreInProgress = isCommittedCardReturn &&
            transitionState.entryOwnsMiuixCardTransition &&
            videoCardDepthBackgroundState.isGestureRestoreInProgressProvider(),
        settleProgress = when {
            !isCommittedCardReturn -> 0f
            // 退出过渡进行中：按 Morph 预算（弹幕/控制层减负，不停播）。
            isCardReturnExitInProgress -> 0.4f
            // 提交后过渡信号已结束：Settle，允许停播收尾。
            else -> 1f
        },
    )
    // Read frame-rate state behind a threshold: only the visible/invisible boundary
    // invalidates composition. Never detach a body that is still fading inside the card.
    val returnBodyAlphaIsInvisible by remember(
        isCommittedCardReturn, liveReturnMorph, transitionState.detailShellSharedBoundsEnabled,
        videoCardDepthBackgroundState, currentLandingState.sourceLayout,
        transitionState.progress, scopedHeroDriver.enabled,
    ) {
        derivedStateOf {
            if (!isCommittedCardReturn || liveReturnMorph) {
                false
            } else {
                val alpha = if (transitionState.detailShellSharedBoundsEnabled) {
                    resolveVideoCardSecondaryContentVisualFrame(
                        morphDepthProgress = videoCardDepthBackgroundState.progressProvider(),
                        phase = videoCardDepthBackgroundState.phaseProvider(),
                        isReturnGestureInProgress =
                            videoCardDepthBackgroundState.isReturnGestureInProgressProvider() ||
                                videoCardDepthBackgroundState.isGestureRestoreInProgressProvider(),
                        motionTier = videoCardDepthBackgroundState.motionTierProvider(),
                        sourceLayout = currentLandingState.sourceLayout,
                        isCommittedCardReturn = isCommittedCardReturn,
                        preserveNativeViewport = scopedHeroDriver.enabled,
                    ).alpha
                } else {
                    resolveVideoDetailReturnContentAlpha(
                        transitionProgress = transitionState.progress.value,
                        isCommittedCardReturn = true,
                    )
                }
                alpha <= 0.02f
            }
        }
    }
    val returnVisualBudget = resolveVideoDetailReturnVisualBudget(
        phase = returnSessionPhase,
        hasRenderableLiveFrame = hasRenderableLiveFrameForReturn,
        ownership = returnCoverOwnership,
        reduceMotion = videoCardDepthBackgroundState.motionTierProvider() ==
            com.android.purebilibili.core.ui.adaptive.MotionTier.Reduced,
        secondaryContentAlpha = if (returnBodyAlphaIsInvisible) 0f else 1f,
    )
    // Budget describes actual ownership; frame readiness alone cannot select LiveMorph.
    val detachSecondaryContentForReturn =
        shouldDetachSecondaryContentForReturnBudget(returnVisualBudget)
    val suppressOverlayControlsForReturn =
        shouldSuppressOverlayControlsForReturnBudget(returnVisualBudget)
    VideoDetailCommentInteractionEffects(
        bvid = bvid,
        openCommentRootRpidFromRoute = openCommentRootRpidFromRoute,
        openCommentTargetRpidFromRoute = openCommentTargetRpidFromRoute,
        subReplyVisible = subReplyVisible,
        subReplyLoading = subReplyLoading,
        showCommentInputState = detailSettingsState.showCommentInputHandle,
        videoSharedPlaybackIntent = videoSharedPlaybackIntent,
        isVideoPlaying = isVideoPlaying,
        viewModel = viewModel,
        player = playerState.player,
    )
    val isPlaybackPaused = relatedParentUiSnapshot?.pausedForCollapse ?: playbackFlags.pausedForCollapse
    SideEffect { collapseState.lastLayoutPaused = isPlaybackPaused }
    val subtitleOverrideState = rememberVideoDetailSubtitleOverrideState(
        context = context,
        lifecycleOwner = lifecycleOwner,
        player = playerState.player,
        uiState = uiState,
        currentBvid = currentBvid,
    )
    var subtitleDisplayModeOverride by subtitleOverrideState.displayModeState
    var subtitleManuallyChanged by subtitleOverrideState.manuallyChangedState

    VideoDetailInitialPageSwitchEffect(
        uiState = uiState,
        viewModel = viewModel,
        currentBvid = currentBvid,
        playbackTargetCid = playbackTargetCid,
        switchPage = playbackActions.switchPage,
    )

    // 🎯 [修复] 确保在 VideoPlayerState 销毁之前通知 MiniPlayerManager 页面退出
    // 必须在 playerState 之后声明此 Effect，这样它会在 playerState.onDispose 之前执行（LIFO 顺序）
    DisposableEffect(playerState) {
        onDispose {
            // 标记页面正在退出
            // 配置切换不标记离开；音频模式/小窗模式为主动保活场景，也不标记离开。
            val isChangingConfigurations = activity?.isChangingConfigurations == true
            val shouldHandleAsNavigationExit = shouldHandleVideoDetailDisposeAsNavigationExit(
                isNavigatingToAudioMode = isNavigatingToAudioMode,
                isNavigatingToMiniMode = isNavigatingToMiniMode,
                isMiniModeActive = miniPlayerManager?.isMiniMode == true,
                isChangingConfigurations = isChangingConfigurations,
                isNavigatingToVideo = resolveIsNavigatingToVideoDuringDispose(
                    localNavigatingToVideo = isNavigatingToVideo,
                    managerNavigatingToVideo = miniPlayerManager?.isNavigatingToVideo == true
                )
            )
            if (shouldHandleAsNavigationExit) {
                com.android.purebilibili.core.util.Logger.d(
                    "VideoDetailScreen",
                    "🛑 Disposing screen as navigation exit, notifying MiniPlayerManager"
                )
                miniPlayerManager?.markLeavingByNavigation(expectedBvid = activePlaybackIdentityRef.bvid)
            } else {
                com.android.purebilibili.core.util.Logger.d(
                    "VideoDetailScreen",
                    "💤 Screen disposed without navigation-exit mark (audioMode=$isNavigatingToAudioMode, miniMode=$isNavigatingToMiniMode, changingConfig=$isChangingConfigurations)"
                )
            }
        }
    }

    //  [性能优化] 生命周期感知：进入后台时暂停播放，返回前台时继续
    //  [修复] 此处逻辑已移至 VideoPlayerState.kt 统一处理
    // 删除冗余的暂停逻辑，避免与 VideoPlayerState 中的生命周期处理冲突
    // VideoPlayerState 会检查 PiP/小窗模式来决定是否暂停

    // 📱 [优化] 综合合并播放器解码真值、API 分P/稿件尺寸与路由软提示
    VideoDetailDecodedVerticalSyncEffect(
        playerState = playerState,
        detailInfo = outputInfo,
        decodedPlayerVerticalState = decodedPlayerVerticalState,
    )
    val isVerticalVideo = knownVerticalVideo ?: false
    val usesPortraitInWindowFullscreenHost = shouldEnablePortraitInWindowFullscreenHost(
        portraitExperienceEnabled = shouldEnablePortraitExperience(),
        useTabletLayout = useTabletLayout,
        useSharedPortraitPlayer = useSharedPortraitPlayer,
        isInPipMode = isPipMode,
        isLandscapeFullscreen = isFullscreenMode,
    )
    val portraitInWindowFullscreenMotion = rememberPortraitInWindowFullscreenMotionState(
        enabled = usesPortraitInWindowFullscreenHost && isVerticalVideo,
        isPortraitFullscreen = isPortraitFullscreen,
        reducedMotion = com.android.purebilibili.core.ui.LocalSystemReduceMotion.current,
        geometry = portraitFullscreenGeometry,
    )
    val activePortraitInWindowFullscreenMotion = portraitInWindowFullscreenMotion.takeIf {
        usesPortraitInWindowFullscreenHost && (isVerticalVideo || it.isMorphing)
    }
    val continuousFullscreenTransitionEnabled = transitionEnabled &&
        isOrientationDrivenFullscreen &&
        orientationPolicyDevice &&
        !isActivityInMultiWindowMode
    val continuousPlayerPhaseState = rememberSaveable(currentBvid) {
        mutableStateOf(
            resolveSettledContinuousPlayerPhase(
                isFullscreenMode = isFullscreenMode,
                isLandscape = isLandscape,
            )
        )
    }
    val continuousPlayerPhase by continuousPlayerPhaseState
    val continuousPlayerProgress = remember(currentBvid) {
        val settled = resolveSettledContinuousPlayerPhase(
            isFullscreenMode = isFullscreenMode,
            isLandscape = isLandscape,
        )
        Animatable(if (settled == ContinuousPlayerTransitionPhase.Fullscreen) 1f else 0f)
    }
    val isContinuousPlayerMorphing = continuousFullscreenTransitionEnabled &&
        continuousPlayerPhase == ContinuousPlayerTransitionPhase.Collapsing
    val collapseMotionSupport = remember { ContinuousPlayerCollapseMotionSupport() }
    SideEffect {
        collapseMotionSupport.awaitingLandscapeRotation =
            continuousPlayerPhase == ContinuousPlayerTransitionPhase.AwaitingLandscape
    }
    val reduceMotionForLandscapeRotation = com.android.purebilibili.core.ui.LocalSystemReduceMotion.current

    val lastPhoneAutoRotateLandscapeAppliedAtMsState = remember { mutableStateOf<Long?>(null) }
    val lastPhoneAutoRotatePortraitAppliedAtMsState = remember { mutableStateOf<Long?>(null) }
    fun recordPhoneOrientationApplied(appliedOrientation: Int) {
        val nowMs = SystemClock.elapsedRealtime()
        if (appliedOrientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
            lastPhoneAutoRotatePortraitAppliedAtMsState.value = nowMs
            lastPhoneAutoRotateLandscapeAppliedAtMsState.value = null
        } else if (isLandscapeRequestedOrientation(appliedOrientation)) {
            lastPhoneAutoRotateLandscapeAppliedAtMsState.value = nowMs
            lastPhoneAutoRotatePortraitAppliedAtMsState.value = null
        }
    }

    fun applyContinuousPlayerDecision(
        decision: ContinuousPlayerTransitionDecision,
        preferJumpcutRotationAnimation: Boolean = false,
        exactLandscapeOrientationOverride: Int? = null,
    ) {
        applyVideoDetailContinuousFullscreenDecision(
            decision = decision,
            continuousPlayerPhaseState = continuousPlayerPhaseState,
            fullscreenRequestState = fullscreenRequestState,
            manualPortraitHoldActiveState = manualPortraitHoldActiveState,
            orientationRequestsAllowed = orientationRequestsAllowed,
            activity = activity,
            displayContext = displayContext,
            fullscreenMode = fullscreenMode,
            systemAutoRotateEnabled = systemAutoRotateEnabled,
            appOrientationPolicy = appOrientationPolicy,
            onOrientationApplied = ::recordPhoneOrientationApplied,
            preferJumpcutRotationAnimation = preferJumpcutRotationAnimation,
            exactLandscapeOrientationOverride = exactLandscapeOrientationOverride,
        )
    }

    VideoDetailContinuousFullscreenEffects(
        continuousFullscreenTransitionEnabled = continuousFullscreenTransitionEnabled,
        continuousPlayerPhaseState = continuousPlayerPhaseState,
        continuousPlayerProgress = continuousPlayerProgress,
        isLandscape = isLandscape,
        isFullscreenMode = isFullscreenMode,
        isPortraitFullscreenState = presentationState.portraitFullscreenState,
        isOrientationDrivenFullscreen = isOrientationDrivenFullscreen,
        orientationRequestsAllowed = orientationRequestsAllowed,
        activity = activity,
        displayContext = displayContext,
        fullscreenRequestState = fullscreenRequestState,
        manualPortraitHoldActiveState = manualPortraitHoldActiveState,
        applyContinuousPlayerDecision = { applyContinuousPlayerDecision(it) },
    )

    val activeVideoSharedTransitionVisualSpec = remember(
        sourceRouteForSharedElement,
        sharedTransitionSourceCornerDp,
        videoSharedPlaybackIntent,
        startInFullscreen,
        autoEnterPortraitFromRoute,
        initialVerticalFromRoute,
        isVerticalVideo,
        useReturningVideoDetailVisualState,
        videoTransitionAdaptiveInfo,
    ) {
        resolveVideoSharedTransitionVisualSpec(
            sourceRoute = sourceRouteForSharedElement,
            sourceCornerDp = sharedTransitionSourceCornerDp,
            playbackIntent = videoSharedPlaybackIntent,
            fullscreen = startInFullscreen,
            autoPortrait = autoEnterPortraitFromRoute,
            initialVertical = initialVerticalFromRoute,
            isVerticalVideo = isVerticalVideo,
            isReturning = useReturningVideoDetailVisualState,
            adaptiveInfo = videoTransitionAdaptiveInfo,
        )
    }

    VideoDetailRequestedOrientationEffect(
        autoRotateEnabled = autoRotateEnabled,
        sensorAutoRotateEnabled = sensorAutoRotateEnabled,
        systemAutoRotateEnabled = systemAutoRotateEnabled,
        appOrientationPolicy = appOrientationPolicy,
        horizontalAdaptationEnabled = horizontalAdaptationEnabled,
        fullscreenMode = fullscreenMode,
        singleVideoPortraitFullscreen = singleVideoPortraitFullscreen,
        useTabletLayout = useTabletLayout,
        isOrientationDrivenFullscreen = isOrientationDrivenFullscreen,
        isFullscreenMode = isFullscreenMode,
        orientationPolicyDevice = orientationPolicyDevice,
        isActivityInMultiWindowMode = isActivityInMultiWindowMode,
        isPipModeState = presentationState.pipModeState,
        userRequestedFullscreen = userRequestedFullscreen,
        manualPortraitHoldActiveState = manualPortraitHoldActiveState,
        isVerticalVideo = isVerticalVideo,
        isPortraitFullscreenState = presentationState.portraitFullscreenState,
        displayContext = displayContext,
        isLandscape = isLandscape,
        isFullscreenPlayerLocked = isFullscreenPlayerLocked,
        orientationRequestsAllowed = orientationRequestsAllowed,
        usesInWindowFullscreen = usesInWindowFullscreen,
        activity = activity,
        windowSizeClass = windowSizeClass,
        lastPhoneAutoRotateLandscapeAppliedAtMsState = lastPhoneAutoRotateLandscapeAppliedAtMsState,
        lastPhoneAutoRotatePortraitAppliedAtMsState = lastPhoneAutoRotatePortraitAppliedAtMsState,
    )

    VideoDetailPhoneAutoRotateEffectsHost(
        context = context,
        activity = activity,
        appOrientationPolicy = appOrientationPolicy,
        sensorAutoRotateEnabled = sensorAutoRotateEnabled,
        systemAutoRotateEnabled = systemAutoRotateEnabled,
        isFullscreenMode = isFullscreenMode,
        fullscreenMode = fullscreenMode,
        useTabletLayout = useTabletLayout,
        orientationPolicyDevice = orientationPolicyDevice,
        isOrientationDrivenFullscreen = isOrientationDrivenFullscreen,
        manualPortraitHoldActive = manualPortraitHoldActive,
        onReleaseManualPortraitHold = { manualPortraitHoldActive = false },
        isActivityInMultiWindowMode = isActivityInMultiWindowMode,
        isPipMode = isPipMode,
        isPortraitFullscreen = isPortraitFullscreen,
        displayContext = displayContext,
        isFullscreenPlayerLocked = isFullscreenPlayerLocked,
        orientationRequestsAllowed = orientationRequestsAllowed,
        latestOrientationRequestsAllowed = latestOrientationRequestsAllowed,
        userRequestedFullscreen = userRequestedFullscreen,
        onClearUserRequestedFullscreen = { fullscreenRequest = VideoDetailFullscreenRequest.None },
        landscapeHoldEnabledState = landscapeHoldEnabledState,
        rotationSensitivityState = rotationSensitivityState,
        lastLandscapeAppliedAtMsState = lastPhoneAutoRotateLandscapeAppliedAtMsState,
        lastPortraitAppliedAtMsState = lastPhoneAutoRotatePortraitAppliedAtMsState,
    )
    val portraitExperienceEnabled = shouldEnablePortraitExperience()
    val useOfficialInlinePortraitDetailExperience = shouldUseOfficialInlinePortraitDetailExperience(
        useTabletLayout = useTabletLayout,
        isVerticalVideo = isVerticalVideo,
        portraitExperienceEnabled = portraitExperienceEnabled,
        directPortraitEntry = directPortraitEntryFromRoute
    )
    val allowStandalonePortraitExperience = portraitExperienceEnabled &&
        !useOfficialInlinePortraitDetailExperience
    // Direct morph: hide phone intro/comment body under the full-bleed shell so only
    // card→fullscreen motion + entry cover / portrait pager are visible.
    val suppressPhoneDetailBodyForDirectPortrait =
        shouldSuppressPhoneDetailBodyForDirectPortraitEntry(
            directPortraitEntry = directPortraitEntryFromRoute,
            isPortraitFullscreen = isPortraitFullscreen
        ) || shouldSuppressPhoneDetailBodyUnderStandalonePortraitPager(
            portraitExperienceEnabled = portraitExperienceEnabled,
            isPortraitFullscreen = isPortraitFullscreen,
            hasPlayableState = uiState is VideoPlaybackUiState.Success ||
                uiState is VideoPlaybackUiState.Loading,
        )
    val isCurrentRouteVideoLoaded = remember(uiState, currentBvid) {
        val success = uiState as? VideoPlaybackUiState.Success
        success?.info?.bvid == currentBvid
    }
    val enterPortraitFullscreen = {
        if (shouldActivatePortraitFullscreenState(portraitExperienceEnabled)) {
            portraitSyncSnapshotBvid = (uiState as? VideoPlaybackUiState.Success)?.info?.bvid
            portraitSyncSnapshotCid = (uiState as? VideoPlaybackUiState.Success)?.info?.cid ?: 0L
            portraitSyncSnapshotPositionMs = playerState.player.currentPosition.coerceAtLeast(0L)
            hasPendingPortraitSync = false
            fullscreenRequest = VideoDetailFullscreenRequest.None
            if (isOrientationDrivenFullscreen) {
                applyContinuousPlayerDecision(
                    reduceContinuousPlayerTransition(
                        phase = continuousPlayerPhase,
                        event = ContinuousPlayerTransitionEvent.EnterPortraitFullscreen,
                    )
                )
            }
            portraitTransitionHandoff.captureFromActiveTexture(playerState.player)
            presentationState.setPortraitFullscreen(true)
        }
    }
    VideoDetailAutoPortraitEntryEffect(
        autoEnterPortraitFromRoute = autoEnterPortraitFromRoute,
        startAudioFromRoute = startAudioFromRoute,
        portraitExperienceEnabled = portraitExperienceEnabled,
        useOfficialInlinePortraitDetailExperience = useOfficialInlinePortraitDetailExperience,
        widthSizeClass = windowSizeClass.widthSizeClass,
        isCurrentRouteVideoLoaded = isCurrentRouteVideoLoaded,
        isVerticalVideo = isVerticalVideo,
        isPortraitFullscreen = isPortraitFullscreen,
        hasAutoEnteredPortraitFromRoute = hasAutoEnteredPortraitFromRoute,
        suppressPortraitAutoEnter = suppressPortraitAutoEnter,
        initialVerticalFromRoute = initialVerticalFromRoute,
        directPortraitEntryFromRoute = directPortraitEntryFromRoute,
        directPortraitEntryEnabledState = directPortraitEntryEnabledState,
        onEnterPortraitFullscreen = {
            enterPortraitFullscreen()
            hasAutoEnteredPortraitFromRoute = true
        },
    )
    val shouldMirrorPortraitProgressToMainPlayer = com.android.purebilibili.feature.video.ui.pager
        .shouldMirrorPortraitProgressToMainPlayer(useSharedPlayer = useSharedPortraitPlayer)
    val latestOnReplaceVideoDetail by rememberUpdatedState(onReplaceVideoDetail)

    val tryApplyPortraitProgressSync = remember(playerState, viewModel) {
        { snapshotBvid: String?, snapshotPositionMs: Long ->
            val currentSuccess = viewModel.uiState.value as? VideoPlaybackUiState.Success
            val currentBvid = currentSuccess?.info?.bvid
            val currentCid = currentSuccess?.info?.cid ?: 0L
            if (!com.android.purebilibili.feature.video.ui.pager.shouldApplyPortraitProgressSync(
                    snapshotBvid = snapshotBvid,
                    snapshotCid = portraitSyncSnapshotCid,
                    currentBvid = currentBvid,
                    currentCid = currentCid
                )
            ) {
                false
            } else {
                playerState.player.seekTo(snapshotPositionMs.coerceAtLeast(0L))
                true
            }
        }
    }

    fun applyPortraitExitRestore() {
        val target = com.android.purebilibili.feature.video.ui.pager.resolvePortraitExitRestoreTarget(
            pendingMainReloadBvidAfterPortrait = pendingMainReloadBvidAfterPortrait,
            portraitPendingSelectionBvid = portraitPendingSelectionBvid,
            portraitSyncSnapshotBvid = portraitSyncSnapshotBvid,
            portraitSyncSnapshotCid = portraitSyncSnapshotCid,
        ) ?: return
        if (com.android.purebilibili.feature.video.ui.pager
                .shouldReplaceVideoDetailRouteAfterPortraitExit(
                    routeBvid = bvid,
                    portraitBvid = target.bvid,
                )
        ) {
            // The inline detail state is scoped to the route key. Mutating it in place leaves
            // Navigation 3 pointing at the entry video and the old route wins again on re-entry.
            // Replace the destination so player, metadata and saved state share one identity.
            presentationState.markNavigatingToVideo()
            miniPlayerManager?.isNavigatingToVideo = true
            val routeReplaced = latestOnReplaceVideoDetail(
                target.bvid,
                target.cid,
                pendingInPageSwitchCoverUrl,
                portraitSyncSnapshotPositionMs.coerceAtLeast(0L),
            )
            if (routeReplaced) return
            miniPlayerManager?.isNavigatingToVideo = false
        }
        val loaded = viewModel.uiState.value as? VideoPlaybackUiState.Success
        presentationState.switchVideo(target.bvid, target.cid)
        if (com.android.purebilibili.feature.video.ui.pager.shouldReloadMainPlayerAfterPortraitExit(
                snapshotBvid = target.bvid,
                snapshotCid = target.cid,
                currentBvid = loaded?.info?.bvid,
                currentCid = loaded?.info?.cid ?: 0L,
            )
        ) {
            // Commit the detail subject together with the portrait exit. Relying on the later
            // currentBvid observer leaves a frame-order race with AnimatedVisibility disposal:
            // the player/cover can already point at page N while title/description still expose
            // the route's first VideoInfo.
            viewModel.loadVideo(
                bvid = target.bvid,
                cid = target.cid.takeIf { it > 0L } ?: 0L,
                autoPlay = resolveAutoPlayOverrideForInternalBvidSync(forceAutoPlay = false),
            )
        }
    }



    // 同步状态到 playerState (可选，用于日志或内部逻辑)
    LaunchedEffect(isPortraitFullscreen) {
        playerState.setPortraitFullscreen(isPortraitFullscreen)
        viewModel.setPortraitPlaybackSessionActive(isPortraitFullscreen)
        val shouldPauseMainPlayer = com.android.purebilibili.feature.video.ui.pager
            .shouldPauseMainPlayerOnPortraitEnter(useSharedPlayer = useSharedPortraitPlayer)
        if (isPortraitFullscreen) {
            isExitingPortraitToHome = false
            if (shouldPauseMainPlayer) {
                playerState.player.pause()
                playerState.player.volume = 0f
                playerState.player.playWhenReady = false
            }
            portraitSyncSnapshotBvid = (uiState as? VideoPlaybackUiState.Success)?.info?.bvid
            portraitSyncSnapshotCid = (uiState as? VideoPlaybackUiState.Success)?.info?.cid ?: 0L
            portraitSyncSnapshotPositionMs = playerState.player.currentPosition.coerceAtLeast(0L)
            hasPendingPortraitSync = shouldPauseMainPlayer
        } else {
             if (shouldPauseMainPlayer) {
                 // 退出时恢复音量 (不自动播放，等待用户操作或 onResume)
                 com.android.purebilibili.core.player.PlayerVolumeController
                     .applyPreferredVolume(playerState.player)
             }
            if (!isExitingPortraitToHome && !com.android.purebilibili.feature.video.ui.pager
                    .shouldApplyDeferredPortraitRestoreOnResume(
                        hasDeferredRestore = hasDeferredPortraitRestoreAfterExternalNavigation,
                        isPortraitFullscreen = isPortraitFullscreen
                    )
            ) {
                applyPortraitExitRestore()
                pendingMainReloadBvidAfterPortrait = null
                portraitPendingSelectionBvid = null
            }
        }
    }

    DisposableEffect(
        lifecycleOwner,
        isPortraitFullscreen,
        hasDeferredPortraitRestoreAfterExternalNavigation,
        pendingMainReloadBvidAfterPortrait,
        portraitPendingSelectionBvid,
        portraitSyncSnapshotBvid,
        portraitSyncSnapshotCid,
    ) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event != androidx.lifecycle.Lifecycle.Event.ON_RESUME) return@LifecycleEventObserver
            if (!com.android.purebilibili.feature.video.ui.pager
                    .shouldApplyDeferredPortraitRestoreOnResume(
                        hasDeferredRestore = hasDeferredPortraitRestoreAfterExternalNavigation,
                        isPortraitFullscreen = isPortraitFullscreen
                    )
            ) {
                return@LifecycleEventObserver
            }
            applyPortraitExitRestore()
            pendingMainReloadBvidAfterPortrait = null
            portraitPendingSelectionBvid = null
            hasDeferredPortraitRestoreAfterExternalNavigation = false
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(viewModel) {
        onDispose {
            viewModel.setPortraitPlaybackSessionActive(false)
        }
    }

    LaunchedEffect(
        uiState,
        hasPendingPortraitSync,
        portraitSyncSnapshotBvid,
        portraitSyncSnapshotPositionMs
    ) {
        if (hasPendingPortraitSync && tryApplyPortraitProgressSync(
                portraitSyncSnapshotBvid,
                portraitSyncSnapshotPositionMs
            )
        ) {
            hasPendingPortraitSync = false
        }
    }

    VideoDetailInternalBvidSyncEffect(
        uiState = uiState,
        viewModel = viewModel,
        miniPlayerManager = miniPlayerManager,
        presentationState = presentationState,
        bvid = bvid,
        currentBvid = currentBvid,
        currentBvidCid = currentBvidCid,
        isPortraitFullscreen = isPortraitFullscreen,
        isVisible = isVisible,
    )

    // 📲 小窗模式（手机/平板统一逻辑）
    // 横屏退出可能恢复进入详情前的竖屏/未指定方向，跨方向飞入的源/目标不在同一坐标系，
    // 直接落位比让位移动画跨窗口更可靠；明确以横屏进入的入口继续使用原有动效。
    val miniMotionAllowedState = rememberUpdatedState(
        isVisible && isScreenActive && !isInPipMode && !isReducedActionMotion &&
            !(isLandscape && !isLandscapeRequestedOrientation(entryRequestedOrientation)) &&
            com.android.purebilibili.core.ui.LocalAppThemeConfig.current.uiEntranceAnimationEnabled,
    )
    val handlePipClick = {
        when (pipEntryAction) {
            PlayerPipEntryAction.SystemPip -> enterVideoDetailSystemPip(
                activity = activity,
                context = context,
                miniPlayerManager = miniPlayerManager,
                player = playerState.player,
                currentBvid = currentBvid,
                videoPlayerBounds = playerHandlesAndQueue.videoPlayerBounds,
                showPipPermissionDialog = playerHandlesAndQueue.showPipPermissionDialog,
            )
            PlayerPipEntryAction.InAppMini -> enterVideoDetailInAppMini(
                miniPlayerManager = miniPlayerManager,
                miniPlayerMotion = miniPlayerMotion,
                miniMotionAllowedState = miniMotionAllowedState,
                player = playerState.player,
                currentBvid = currentBvid,
                uiState = uiState,
                presentationState = presentationState,
                onHomeClick = { latestOnHomeClick() },
                onBack = onBack,
            )
        }
    }


    VideoDetailCommentInitEffect(
        detailContentState = detailContentState,
        commentViewModel = commentViewModel,
        preferredCommentSortModeState = detailSettingsState.preferredCommentSortModeHandle,
        isVisible = isVisible,
        entryCommentsReady = entryCommentsReady,
        openCommentRootRpidFromRoute = openCommentRootRpidFromRoute,
        openCommentTargetRpidFromRoute = openCommentTargetRpidFromRoute,
        hasHandledCommentRootFromRoute = hasHandledCommentRootFromRoute,
        onSelectCommentTab = { selectedVideoContentTabIndex = 1 },
        onMarkCommentRootHandled = { hasHandledCommentRootFromRoute = it },
    )

    VideoDetailPlaybackMetadataEffect(
        uiState = uiState,
        isVisible = isVisible,
        playerState = playerState,
        viewModel = viewModel,
        miniPlayerManager = miniPlayerManager,
        currentBvid = currentBvid,
        coverUrl = coverUrl,
        isPortraitFullscreen = isPortraitFullscreen,
        useSharedPortraitPlayer = useSharedPortraitPlayer,
        portraitSyncSnapshotBvid = portraitSyncSnapshotBvid,
        portraitSyncSnapshotCid = portraitSyncSnapshotCid,
    )

    VideoDetailNearbyControlsEffect(
        player = playerState.player,
        uiState = uiState,
        currentBvid = currentBvid,
        isVisible = isVisible,
        viewModel = viewModel,
    )

    //  弹幕加载逻辑已移至 VideoPlayerState 内部处理
    // 避免在此处重复消耗 InputStream

    val sameParentPhoneFullscreenRef = remember(currentBvid) { BooleanArray(1) }

    fun commitChangeFullscreen(
        event: ContinuousPlayerTransitionEvent,
        preferJumpcutRotationAnimation: Boolean = false,
        exactLandscapeOrientationOverride: Int? = null,
    ) {
        // 仅跨父宿主迁移（平板分栏/折痕全屏）时同步抓取 TextureView 帧垫底；
        // 手机单列同父容器全屏不触发 AndroidView detach，无需同步回读位图。
        if (!sameParentPhoneFullscreenRef[0] && !isPortraitFullscreen && !isPipMode) {
            portraitTransitionHandoff.captureFromActiveTexture(
                player = playerState.player,
                capturedInFullscreen = isFullscreenMode,
            )
        }
        changeVideoDetailFullscreen(
            event = event,
            activity = context.findActivity(),
            player = playerState.player,
            isFullscreenMode = isFullscreenMode,
            isPortraitFullscreenState = presentationState.portraitFullscreenState,
            isPipModeState = presentationState.pipModeState,
            isLandscape = isLandscape,
            isVerticalVideo = isVerticalVideo,
            isOrientationDrivenFullscreen = isOrientationDrivenFullscreen,
            orientationPolicyDevice = orientationPolicyDevice,
            fullscreenMode = fullscreenMode,
            horizontalAdaptationEnabled = effectiveHorizontalAdaptation,
            systemAutoRotateEnabled = systemAutoRotateEnabled,
            appOrientationPolicy = appOrientationPolicy,
            displayContext = displayContext,
            fullscreenRequestState = fullscreenRequestState,
            manualPortraitHoldActiveState = manualPortraitHoldActiveState,
            preserveCurrentFrameOnFullscreenChangeState = preserveCurrentFrameOnFullscreenChangeState,
            pendingFullscreenPositionRestoreMs = pendingFullscreenPositionRestoreMs,
            continuousFullscreenTransitionEnabled = continuousFullscreenTransitionEnabled,
            continuousPlayerPhaseState = continuousPlayerPhaseState,
            applyContinuousPlayerDecision = { decision ->
                applyContinuousPlayerDecision(
                    decision = decision,
                    preferJumpcutRotationAnimation = preferJumpcutRotationAnimation,
                    exactLandscapeOrientationOverride = exactLandscapeOrientationOverride,
                )
            },
            latestOnImmersivePlaybackChangedState = latestOnImmersivePlaybackChangedState,
            onOrientationApplied = ::recordPhoneOrientationApplied,
        )
    }

    val phoneLandscapeRotationState = rememberPhoneInWindowLandscapeRotationState(
        isLandscape = isLandscape,
        isFullscreenMode = isFullscreenMode,
        isPortraitFullscreen = isPortraitFullscreen,
        isInPipMode = isPipMode,
        onCommitLandscapeOrientation = { pendingEvent, exactOrientation ->
            commitChangeFullscreen(
                event = pendingEvent,
                preferJumpcutRotationAnimation = true,
                exactLandscapeOrientationOverride = exactOrientation,
            )
        },
        onSettledRestoreSeamless = {
            context.findActivity()?.restoreSeamlessRotationAnimationIfSupported()
        },
        onTimeoutAbort = {
            portraitTransitionHandoff.clear()
            if (!isLandscape && !isFullscreenMode) {
                fullscreenRequest = VideoDetailFullscreenRequest.None
                if (continuousPlayerPhaseState.value == ContinuousPlayerTransitionPhase.AwaitingLandscape) {
                    continuousPlayerPhaseState.value = ContinuousPlayerTransitionPhase.Inline
                }
            }
        },
    )

    fun changeFullscreen(event: ContinuousPlayerTransitionEvent) {
        val isEnteringEvent = event == ContinuousPlayerTransitionEvent.Toggle ||
            event == ContinuousPlayerTransitionEvent.EnterFullscreen
        if (phoneLandscapeRotationState.isActive) {
            if (event == ContinuousPlayerTransitionEvent.ExitFullscreen ||
                event == ContinuousPlayerTransitionEvent.Toggle
            ) {
                phoneLandscapeRotationState.settle()
                context.findActivity()?.restoreSeamlessRotationAnimationIfSupported()
                return
            }
        }
        val enterSinglePortrait = event == ContinuousPlayerTransitionEvent.Toggle && !isFullscreenMode &&
            resolvePhoneFullscreenEnterOrientation(fullscreenMode, isVerticalVideo) == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        val inlineBounds = portraitFullscreenGeometry.playerBoundsInRoot
        val rootSize = portraitFullscreenGeometry.rootSize
        if (isEnteringEvent && shouldUsePhoneInWindowLandscapeRotation(
                continuousFullscreenTransitionEnabled = continuousFullscreenTransitionEnabled,
                useTabletLayout = useTabletLayout,
                isLandscape = isLandscape,
                isFullscreenMode = isFullscreenMode,
                isPortraitFullscreen = isPortraitFullscreen,
                isInPipMode = isPipMode,
                enterSinglePortrait = enterSinglePortrait,
                reducedMotion = reduceMotionForLandscapeRotation,
                surfaceTransformSupported = collapseMotionSupport.surfaceTransformSupported,
                inlineBounds = inlineBounds,
                rootSize = rootSize,
            )
        ) {
            val requestedOrientation = resolvePhoneFullscreenEnterOrientation(
                fullscreenMode = fullscreenMode,
                isVerticalVideo = false,
            ) ?: ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            val exactOrientation = resolveExactPhoneLandscapeRotationOrientation(
                requestedOrientation = requestedOrientation,
                currentDisplayRotation = displayContext.displayRotation,
            )
            phoneLandscapeRotationState.beginEnter(
                event = event,
                inlineBounds = inlineBounds!!,
                windowSize = rootSize,
                exactOrientation = exactOrientation,
                inlineTopInsetPx = collapseMotionSupport.inlineTopInsetPx,
                videoAspect = collapseMotionSupport.videoAspect,
            )
            return
        }
        commitChangeFullscreen(event = event)
    }
    val toggleFullscreen = { changeFullscreen(ContinuousPlayerTransitionEvent.Toggle) }

    VideoDetailRestoreInlineInputAfterFullscreen(
        currentBvid = currentBvid,
        isFullscreenMode = isFullscreenMode,
        isPortraitFullscreenState = presentationState.portraitFullscreenState,
        introListState = introListState,
        commentListState = commentListState,
        videoContentPagerState = videoContentPagerState,
        continuousPlayerPhaseState = continuousPlayerPhaseState,
    )

    fun exitPortraitToDetail() {
        // TextureView 模式下同步捕获当前播放帧垫底并立即退出触发弹簧缩回；
        // HDR / SurfaceView / Anime4K 等场景回退原有异步截帧兜底。
        if (portraitTransitionHandoff.captureFromActiveTexture(playerState.player)) {
            presentationState.setPortraitFullscreen(false)
            return
        }
        portraitExitFrame.exit(
            player = playerState.player,
            stillInPortrait = { presentationState.portraitFullscreenState.value && !presentationState.pipModeState.value },
            leave = { presentationState.setPortraitFullscreen(false) },
        )
    }

    fun currentLocalBackTarget() = if (phoneLandscapeRotationState.isActive) {
        VideoDetailLocalBackTarget.EXIT_LANDSCAPE_FULLSCREEN
    } else {
        resolveVideoDetailLocalBackTarget(
            isLandscapeFullscreen = isFullscreenMode,
            isPortraitFullscreen = isPortraitFullscreen,
            directPortraitEntry = directPortraitEntryFromRoute,
            continuousPlayerPhase = continuousPlayerPhase.takeIf { continuousFullscreenTransitionEnabled },
            landscapeBackShowsComments = landscapeBackShowsCommentsState.value,
            canShowLandscapeComments = canShowLandscapeComments && !singleVideoPortraitFullscreen,
            landscapeCommentsVisible = landscapeCommentPanelVisible,
        )
    }
    fun consumeLocalBack(): Boolean {
        return when (currentLocalBackTarget()) {
            VideoDetailLocalBackTarget.EXIT_PORTRAIT_FULLSCREEN -> {
                exitPortraitToDetail()
                true
            }
            VideoDetailLocalBackTarget.EXIT_LANDSCAPE_FULLSCREEN -> {
                changeFullscreen(ContinuousPlayerTransitionEvent.ExitFullscreen)
                true
            }
            VideoDetailLocalBackTarget.EXIT_THEATER_MODE -> false
            VideoDetailLocalBackTarget.NAVIGATE_BACK -> false
            VideoDetailLocalBackTarget.SHOW_LANDSCAPE_COMMENTS -> {
                landscapeCommentCloseProgress.floatValue = 1f
                landscapeCommentPanelVisible = true
                true
            }
            VideoDetailLocalBackTarget.NAVIGATE_BACK_KEEP_LANDSCAPE -> {
                preserveLandscapeOnNavigationBack = true
                activity?.let(com.android.purebilibili.feature.video.VideoActivityLauncher::keepLandscapeForBack)
                handleBack()
                true
            }
        }
    }
    val handlePlayerBack = {
        if (!consumeLocalBack()) handleBack()
    }
    val localBackTarget = currentLocalBackTarget()
    val localBackEventState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = localBackEventState,
        // 保留的分栏详情仍在组合中；隐藏或已交出页面控制权后不能截获前台页面的返回。
        isBackEnabled = isVisible && isOrientationOwner &&
            localBackTarget != VideoDetailLocalBackTarget.NAVIGATE_BACK,
        onBackCompleted = {
            com.android.purebilibili.core.util.Logger.d("VideoInputTrace") {
                "local_back_completed target=$localBackTarget fullscreen=$isFullscreenMode portraitFs=$isPortraitFullscreen"
            }
            consumeLocalBack()
        },
    )

    // 以下 BackHandler 会阻止 Compose Navigation 的返回路由动画，由根导航统一处理。
    // 显式点击返回时由 handleBack 提前标记 returning，系统路径仍由 onDispose 兜底标记。
    // BackHandler(enabled = !isFullscreenMode && !isPortraitFullscreen, onBack = handleBack)


    // 清理逻辑（markLeavingByNavigation、restoreStatusBar）已移至 DisposableEffect.onDispose

    // 沉浸式状态栏控制
    var playerChromeCollapsedByScroll by remember(currentBvid) { mutableStateOf(false) }
    val uiSuccessState = uiState as? VideoPlaybackUiState.Success
    val statusBarCid = uiSuccessState?.info?.takeIf { it.bvid == currentBvid }?.cid ?: playbackTargetCid
    val systemBarsState = rememberVideoDetailSystemBarsCoordinator(
        view = view,
        window = window,
        insetsController = insetsController,
        currentBvid = currentBvid,
        statusBarCid = statusBarCid,
        playerChromeCollapsedByScroll = playerChromeCollapsedByScroll,
        useTabletLayout = useTabletLayout,
        isLandscape = isLandscape,
        isFullscreenMode = isFullscreenMode,
        isPortraitFullscreen = isPortraitFullscreen,
        isPipMode = isPipMode,
        isScreenActive = isScreenActive,
        immersiveVideoPageStatusBar = immersiveVideoPageStatusBar,
        hideGlobalStatusBar = hideGlobalStatusBar,
        reapplyGeneration = systemBarsReapplyGeneration,
    )
    val darkStatusBarIcons = systemBarsState.darkStatusBarIcons
    val systemBarsVisibilityPolicy = systemBarsState.visibilityPolicy
    val useTabletPlayerStatusBarBackdrop = systemBarsState.useTabletPlayerStatusBarBackdrop

    LaunchedEffect(uiSuccessState?.info?.bvid, currentBvid) {
        // Loaded target matched; drop transitional cover.
        if (
            pendingInPageSwitchCoverUrl.isNotBlank() &&
            uiSuccessState?.info?.bvid == currentBvid
        ) {
            pendingInPageSwitchCoverUrl = ""
        }
    }
    val targetInfo = outputInfo ?: detailContentState?.info?.takeIf { it.bvid == outputBvid }
    val videoPlayerSectionTarget = remember(
        bvid, coverUrl, outputSwitch, advance,
        pendingInPageSwitchCoverUrl, targetInfo?.ugc_season, targetInfo?.pic,
    ) {
        val seasonCover = resolveUgcSeasonEpisodeCoverUrl(
            ugcSeason = targetInfo?.ugc_season,
            targetBvid = outputBvid,
            targetCid = outputRequestCid,
        )
        resolveVideoPlayerSectionTarget(
            routeBvid = bvid,
            routeCoverUrl = coverUrl,
            currentBvid = outputBvid,
            requestCid = outputRequestCid,
            switchedCoverUrl = listOf(
                outputSwitch.cover,
                pendingInPageSwitchCoverUrl.takeIf { advance == null }.orEmpty(),
                seasonCover,
                targetInfo?.pic.orEmpty(),
            ).firstOrNull { it.isNotBlank() }.orEmpty(),
        ).copy(switchKind = outputSwitch.kind)
    }
    val shouldSuppressSubtitleOverlay = suppressOverlayControlsForReturn || (
        useSharedPortraitPlayer &&
        !isPortraitFullscreen &&
        pendingMainReloadBvidAfterPortrait != null &&
        (
            pendingMainReloadBvidAfterPortrait != uiSuccessState?.info?.bvid ||
                (portraitSyncSnapshotCid > 0L && portraitSyncSnapshotCid != (uiSuccessState?.info?.cid ?: 0L))
            )
        )
    val inputState = rememberDetailInputState(context, viewModel, uiStateHandle)
    val danmakuSendPreferenceScope = rememberCoroutineScope()
    val continuousPlayerUnitState = remember { mutableFloatStateOf(1f) }
    // Entry lifetime, not BVID lifetime: once attached, never defer the player again.
    val continuousPlayerHostMounted = remember { mutableStateOf(false) }
    val deferInlinePlayerHost = deferVideoDetailEntryContent && !useTabletLayout &&
        (!transitionEnabled || shellSharedBoundsLikely)
    val playerHostReady = entryPlaybackReady || uiState is VideoPlaybackUiState.Error
    var collapsedPlayerMoreRequested by remember(currentBvid) { mutableStateOf(false) }
    val collapsedPlayerMoreSource = rememberAppGlassMenuSource()
    val continuousPlayerRenderer = rememberUpdatedState<@Composable (ContinuousPlayerHostLayout) -> Unit> { layout ->
        val mountPlayerHost = shouldMountVideoDetailPlayerHost(
            alreadyMounted = continuousPlayerHostMounted.value,
            // 普通导航也在已有的播放阶段挂载重控件。分栏、复用播放器和全屏走原有路径。
            deferEntryLoad = deferInlinePlayerHost,
            entryPlaybackReady = playerHostReady,
            hasResidentCover = hasResidentReturnCover,
            preserveLivePlayer = reuseFromMiniPlayerAtEntry || hasRenderedFirstFrameForReturn ||
                layout.isFullscreen || isPipMode,
        )
        // Both glass and native card morphs keep the existing outer resident cover/chrome.
        // Only first attachment of the heavy controls/gestures/settings tree waits for entry;
        // native layout, cover reveal and an already attached/live surface stay unchanged.
        // 竖屏全屏 pager 接管共享播放器后，内联 host 必须退出 composition。
        if (mountPlayerHost && !suppressPhoneDetailBodyForDirectPortrait && !isPortraitFullscreen) {
            SideEffect {
                continuousPlayerHostMounted.value = true
            }
            val engagementState by engagementStateHandle
            val sponsorSegment by detailSettingsState.sponsorSegmentHandle
            val showSponsorSkipButton by detailSettingsState.showSponsorSkipButtonHandle
            val sponsorUndoSkipState by detailSettingsState.sponsorUndoSkipStateHandle
            val sponsorMuteBannerState by detailSettingsState.sponsorMuteBannerStateHandle
            val sponsorContributionState by detailSettingsState.sponsorContributionStateHandle
            val sleepTimerMinutes by playerHandlesAndQueue.sleepTimerMinutesHandle
            val showDanmakuDialog by inputState.showDanmaku
            val isSendingDanmaku by inputState.sendingDanmaku
            val composerDrafts by inputState.drafts
            val sendPreferences by inputState.preferences
            PortraitInlineVideoPlayerHost(
            moreMenuRequested = collapsedPlayerMoreRequested,
            moreMenuSource = collapsedPlayerMoreSource,
            onMoreMenuRequestConsumed = { collapsedPlayerMoreRequested = false },
            modifier = layout.modifier
                .trackVideoDetailPipSourceBounds(
                    videoPlayerBounds = playerHandlesAndQueue.videoPlayerBounds,
                    freezeProvider = {
                        isPipMode || phoneLandscapeRotationState.isActive ||
                            shouldFreezeVideoDetailPlayerBounds(
                                continuousPlayerMorphing = isContinuousPlayerMorphing,
                                ownsCardTransition = transitionState.entryOwnsMiuixCardTransition,
                                committedCardReturn = isCommittedCardReturn,
                                exposure = videoCardDepthBackgroundState.exposureProvider(),
                            )
                    },
                )
                .onPlaced { entryPlayerPlaced.value = true },
            animatedViewportWidth = layout.viewportWidth,
            viewportWidthProvider = layout.viewportWidthProvider,
            contentTopInset = layout.contentTopInset,
            statusBarBackdrop = layout.statusBarBackdrop,
            inlinePlayerAlpha = layout.alpha,
            inlinePlayerScale = layout.scale,
            isFullscreen = layout.isFullscreen,
            playerState = playerState,
            uiState = if (uiSuccessState != null && outputInfo == null &&
                !viewModel.isCurrentPlaybackSnapshot(uiSuccessState)
            ) VideoPlaybackUiState.Loading.Initial else uiState,
            engagementState = engagementState,
            engagementActions = engagementActions,
            isPipMode = isPipMode,
            transitionEnabled = detailChildTransitionEnabled,
            transitionChromeAlphaProvider = videoCardDetailChromeAlphaProvider,
            danmakuHostActive = !hasCommittedRelatedVideoNavigation && !phoneLandscapeRotationState.isActive,
            keepScreenOnEnabled = detailKeepScreenOnEnabled,
            suppressTransientOverlaysForTransition = suppressOverlayControlsForReturn || phoneLandscapeRotationState.isActive,
            showPlaybackErrorNotice = detailContentState != null,
            onToggleFullscreen = { toggleFullscreen() },
            playbackActions = playbackActions,
            onDoubleTapLike = engagementViewModel::toggleLike,
            onBack = handlePlayerBack,
            onHomeClick = {
                handleTopBarAction(resolveVideoDetailTopBarAction(isHomeButton = true))
            },
            videoPlayerSectionTarget = videoPlayerSectionTarget,
            residentCoverSource = residentCoverSource,
            sponsorSegment = sponsorSegment,
            showSponsorSkipButton = showSponsorSkipButton,
            sponsorUndoSkipState = sponsorUndoSkipState,
            sponsorMuteBannerState = sponsorMuteBannerState,
            sponsorContributionState = sponsorContributionState,
            sleepTimerMinutes = sleepTimerMinutes,
            viewPoints = playerHandlesAndQueue.viewPointsHandle.value,
            pbpProgressData = playerHandlesAndQueue.pbpProgressDataHandle.value.takeIf { playerHandlesAndQueue.progressPeakDanmakuEnabledHandle.value },
            sponsorProgressMarkers = playerHandlesAndQueue.sponsorProgressMarkersHandle.value,
            sponsorSegmentInfo = playerHandlesAndQueue.sponsorSegmentInfoHandle.value,
            isVerticalVideo = isVerticalVideo,
            onPortraitFullscreen = { enterPortraitFullscreen() },
            isPortraitFullscreen = isPortraitFullscreen,
            onPipClick = handlePipClick,
            codecPreference = playerHandlesAndQueue.codecPreferenceHandle.value,
            secondCodecPreference = playerHandlesAndQueue.secondCodecPreferenceHandle.value,
            audioQualityPreference = playerHandlesAndQueue.audioQualityPreferenceHandle.value,
            onNavigateToAudioMode = {
                viewModel.setAudioMode(true)
                presentationState.markNavigatingToAudioMode()
                onNavigateToAudioMode()
            },
            forceCoverOnly = forceCoverOnlyForLiveSafeReturn ||
                shouldForceBackPreviewPlayerCover(
                    keepLoadedContentForBackPreview = keepLoadedContentForBackPreview,
                    bindLivePlayerForBackPreview = bindLivePlayerForBackPreview,
                ),
            preserveCurrentFrameOnFullscreenChange = preserveCurrentFrameOnFullscreenChange,
            liveBackPreview = bindLivePlayerForBackPreview,
            useTextureSurfaceForNavigation = liveSurfaceCardTransitionEnabled,
            isPlayerSurfaceReady = isPlayerSurfaceReady,
            predictiveBackCancelRecoveryGeneration = predictiveBackCancelRecoveryGeneration,
            allowLivePlayerSharedElement = allowLivePlayerSharedElement,
            sourceRouteForSharedElement = sourceRouteForSharedElement,
            preserveSourceCardCornerDuringSharedReturn =
                transitionState.detailShellSharedBoundsEnabled && useReturningVideoDetailVisualState,
            suppressSubtitleOverlay = shouldSuppressSubtitleOverlay,
            subtitleDisplayModePreferenceOverride = subtitleDisplayModeOverride,
            onSubtitleDisplayModePreferenceOverrideChange = {
                subtitleManuallyChanged = true
                subtitleDisplayModeOverride = it
            },
            fullscreenExtras = ContinuousPlayerFullscreenExtras(
                commentStateHandle = commentStateHandle,
                danmakuComposerVisible = showDanmakuDialog && isFullscreenMode,
                onDismissDanmakuComposer = viewModel::hideDanmakuSendDialog,
                onSendDanmakuComposer = viewModel::sendDanmaku,
                isSendingDanmakuComposer = isSendingDanmaku,
                danmakuComposerInitialText = composerDrafts.danmaku.text,
                danmakuComposerInitialAttentionCommand =
                    composerDrafts.danmaku.attentionCommand,
                danmakuComposerInitialColor = sendPreferences.color,
                danmakuComposerInitialMode = sendPreferences.mode,
                danmakuComposerInitialFontSize = sendPreferences.fontSize,
                onDanmakuComposerDraftChange = viewModel::updateDanmakuDraft,
                onDanmakuComposerSelectionChange = { color, mode, fontSize ->
                    danmakuSendPreferenceScope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setDanmakuSendColor(context, color)
                        com.android.purebilibili.core.store.SettingsManager
                            .setDanmakuSendMode(context, mode)
                        com.android.purebilibili.core.store.SettingsManager
                            .setDanmakuSendFontSize(context, fontSize)
                    }
                },
                currentPlayMode = playerHandlesAndQueue.currentPlayMode,
                onPlayModeClick = { PlaylistManager.togglePlayMode() },
                onSaveCover = { viewModel.saveCover(context) },
                onDownloadAudio = { viewModel.downloadAudio(context) },
                relatedVideos = uiSuccessState?.related.orEmpty(),
                ugcSeason = uiSuccessState?.info?.ugc_season,
                isFollowed = engagementState.isFollowing,
                followStatusKnown = engagementState.followStatusKnown,
                isFollowSubmitting = engagementState.isFollowSubmitting,
                isTripleSubmitting = engagementState.isTripleSubmitting,
                isLiked = engagementState.isLiked,
                likeStatusKnown = engagementState.likeStatusKnown,
                isCoined = engagementState.coinCount > 0,
                isFavorited = engagementState.isFavorited,
                onToggleFollow = engagementViewModel::toggleFollow,
                onFollow = engagementActions.followOwner,
                onToggleLike = engagementViewModel::toggleLike,
                onDislike = engagementViewModel::toggleDislike,
                onCoin = engagementViewModel::openCoinDialog,
                onToggleFavorite = {
                    openFavoriteFolders(VideoFavoriteEntryPoint.FullscreenOverlay, false)
                },
                onTriple = engagementViewModel::doTripleAction,
                onRelatedVideoClick = navigateToRelatedVideo,
                onPageSelect = playbackActions.switchPage,
                hasExternalPlaylist = playerHandlesAndQueue.shouldShowExternalPlaylistQueueBar,
                onExternalPlaylistClick = { showExternalPlaylistQueueSheetState.value = true },
                onLandscapeCommentClick = if (canShowLandscapeComments) ({
                    landscapeCommentPanelVisible = !landscapeCommentPanelVisible
                }) else null,
                landscapeCommentPanelVisible = canShowLandscapeComments && landscapeCommentPanelVisible,
                landscapeCommentPanelOnLeft = landscapeCommentPanelOnLeft,
                landscapeCommentCloseProgressProvider = { landscapeCommentCloseProgress.floatValue },
            ),
        )
        }
    }
    val continuousPlayerContent = remember {
        movableContentOf<ContinuousPlayerHostLayout> { layout ->
            continuousPlayerRenderer.value(layout)
        }
    }
    // 在主题提供器外创建两个内容槽，提供器只接收槽位引用。
    val routeSheetMainContent: @Composable BoxScope.() -> Unit = {
        val inlineOccludedByPortraitPager = isPortraitFullscreen &&
            activePortraitInWindowFullscreenMotion?.isMorphing != true
        androidx.compose.runtime.CompositionLocalProvider(
            com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed provides
                (com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed.current &&
                    !inlineOccludedByPortraitPager),
            com.android.purebilibili.core.ui.LocalVisualWorkAllowed provides
                (com.android.purebilibili.core.ui.LocalVisualWorkAllowed.current &&
                    !inlineOccludedByPortraitPager),
        ) {
        val engagementState by engagementStateHandle
        val sleepTimerMinutes by playerHandlesAndQueue.sleepTimerMinutesHandle
        val fullscreenDensity = androidx.compose.ui.platform.LocalDensity.current
        val tabletopPartition = com.android.purebilibili.core.util.resolvePlayerTabletopLayoutPolicy(
            foldPosture = appWindowAdaptiveInfo.posture,
            hingeOrientation = appWindowAdaptiveInfo.foldingFeature.hingeOrientation,
            hingeTopPx = appWindowAdaptiveInfo.foldingFeature.hingeBounds?.top,
            hingeBottomPx = appWindowAdaptiveInfo.foldingFeature.hingeBounds?.bottom,
            windowWidthPx = with(fullscreenDensity) { effectiveLayoutWidthDp.dp.roundToPx() },
            windowHeightPx = with(fullscreenDensity) { effectiveLayoutHeightDp.dp.roundToPx() },
            density = fullscreenDensity.density,
        )
        // Tabletop 由播放器内部划分上屏媒体与下屏控制；其它物理遮挡铰链仍使用安全 pane。
        val fullscreenOccludingHingePresent = isFullscreenMode &&
            !tabletopPartition.isTabletop &&
            appWindowAdaptiveInfo.foldingFeature.layoutHinges().any { it.isOccluding }
        // 系统小窗只承接播放面：PiP 窗口尺寸与详情页排版无关，内联竖屏页、平板分栏和竖屏流
        // 装饰塞进小窗都会错位，因此与横屏全屏共用同一层播放面。
        // 竖屏全屏由 PortraitVideoPager 持有播放面，保持挂载、由 pager 自己隐藏装饰层。
        val pipPlayerOnlyLayer = isPipMode && !isPortraitFullscreen
        val largeScreenGeometry = remember(currentBvid) { LargeScreenVideoTransitionGeometry() }
        val tabletStatusBarBackdrop = if (useTabletPlayerStatusBarBackdrop) {
            rememberInlineVideoStatusBarState(
                enabled = true,
                height = WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout)
                    .asPaddingValues().calculateTopPadding(),
                bvid = currentBvid,
                cid = statusBarCid,
                player = playerState.player,
                collapseProgress = remember { mutableFloatStateOf(0f) },
            )
        } else null
        val usesLargeScreenFullscreenHost = shouldEnableLargeScreenInWindowFullscreenHost(
            useLargeScreenLayout = useTabletLayout,
            isOrientationDrivenFullscreen = isOrientationDrivenFullscreen,
            isTabletopPosture = tabletopPartition.isTabletop,
            isInPipMode = isPipMode,
            isPortraitFullscreen = isPortraitFullscreen,
            isHingeSplitPane = fullscreenOccludingHingePresent,
            allowSingleColumnInWindow = !useTabletLayout,
        )
        val largeScreenInWindowFullscreenMotion = rememberLargeScreenInWindowFullscreenMotionState(
            enabled = usesLargeScreenFullscreenHost,
            isFullscreenMode = isFullscreenMode,
            reducedMotion = com.android.purebilibili.core.ui.LocalSystemReduceMotion.current,
            geometry = largeScreenGeometry,
        )
        val fullscreenMotion = largeScreenInWindowFullscreenMotion.takeIf { usesLargeScreenFullscreenHost }
        val fullscreenHostActive = isFullscreenMode || pipPlayerOnlyLayer
        // 进全屏时保活底层详情正文树，消除退出横屏回到竖屏时的整树重建掉帧：
        // - 锁定进全屏前的布局形态，避免手机横屏窗口短暂变宽误切平板分支；
        // - 手机单列非折痕全屏下播放器留在同一父容器内，仅切约束不跨父节点搬运 AndroidView；
        // - 平板分栏/折痕全屏由顶层全屏宿主唯一挂载 movableContentOf 播放器，满足单挂载铁律。
        var retainedInlineUseTabletLayout by remember(currentBvid) { mutableStateOf(useTabletLayout) }
        if (!fullscreenHostActive) {
            retainedInlineUseTabletLayout = useTabletLayout
        }
        val sameParentPhoneFullscreen = shouldHostPhoneFullscreenInSameParent(
            retainedInlineUseTabletLayout = retainedInlineUseTabletLayout,
            fullscreenOccludingHingePresent = fullscreenOccludingHingePresent,
        )
        SideEffect { sameParentPhoneFullscreenRef[0] = sameParentPhoneFullscreen }
        val mountTopLevelFullscreenHost = fullscreenHostActive && !sameParentPhoneFullscreen
        val phoneFullscreenInSameParentActive = fullscreenHostActive && sameParentPhoneFullscreen
        val lastFullscreenHostActiveRef = remember(currentBvid) { BooleanArray(1) { fullscreenHostActive } }
        if (lastFullscreenHostActiveRef[0] != fullscreenHostActive) {
            val wasFullscreenHostActive = lastFullscreenHostActiveRef[0]
            lastFullscreenHostActiveRef[0] = fullscreenHostActive
            if (com.android.purebilibili.feature.video.ui.section.shouldCaptureHandoffOnFullscreenHostChange(
                    previousFullscreenHostActive = wasFullscreenHostActive,
                    currentFullscreenHostActive = fullscreenHostActive,
                    isPortraitFullscreen = isPortraitFullscreen,
                    isInPipMode = isPipMode,
                    usesSameParentFullscreenHost = sameParentPhoneFullscreen,
                )
            ) {
                // 在跨父宿主 movableContentOf 触发 PlayerView detach 前同步抓取最新一帧。
                portraitTransitionHandoff.captureFromActiveTexture(
                    player = playerState.player,
                    capturedInFullscreen = wasFullscreenHostActive,
                )
            }
        }
        val suspendInlineTreeForFullscreen = largeScreenInWindowFullscreenMotion
            .shouldSuspendInlineTree(fullscreenHostMounted = mountTopLevelFullscreenHost)
        // 仅在全屏宿主接管期间冻结内联槽位几何，防止挂起或系统栏变化覆写；
        // 退出全屏恢复内联布局时立即可采到最新槽位（兼容全屏期间旋转或分屏缩放），
        // 且 recordPlayer 位于 exitLayer 之前，不会被退场变形污染。
        SideEffect {
            largeScreenGeometry.freezeBoundsUpdates = mountTopLevelFullscreenHost
        }

        CompositionLocalProvider(
            LocalContinuousPlayerCollapseMotionSupport provides collapseMotionSupport,
            LocalLargeScreenInWindowFullscreenMotion provides fullscreenMotion,
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned(largeScreenGeometry::recordRoot),
        ) {
            // 底层：常驻详情页树（顶层全屏宿主接管时挂起整棵内联树；手机同父容器全屏仅在内部挂起正文区）。
            CompositionLocalProvider(
                com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed provides
                    (com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed.current &&
                        !mountTopLevelFullscreenHost),
                com.android.purebilibili.core.ui.LocalVisualWorkAllowed provides
                    (com.android.purebilibili.core.ui.LocalVisualWorkAllowed.current &&
                        !mountTopLevelFullscreenHost),
                com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed provides
                    (com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current &&
                        !mountTopLevelFullscreenHost),
            ) {
                // Full-viewport host for Miuix landing chrome (stacked home + side-by-side
                // related). Anchors are entry-space; never nest under the player column.
                val largeScreenTransition = com.android.purebilibili.core.ui.transition
                    .LocalMiuixVideoCardTransitionState.current
                val wholeCardReturn = rememberVideoDetailWholeCardReturn(
                    bvid = bvid,
                    sourceRoute = sourceRouteForSharedElement,
                    ownsTransition = transitionState.entryOwnsMiuixCardTransition && largeScreenTransition.enabled,
                    committedReturn = isCommittedCardReturn,
                    keepLoadedContentForBackPreview = keepLoadedContentForBackPreview,
                    sourceBounds = largeScreenTransition.sourceBoundsProvider(),
                    sourceLayout = largeScreenTransition.sourceLayout,
                    isNowPlayingBar = largeScreenTransition.sourceChromeSnapshot?.isNowPlayingBar == true,
                    depthProvider = largeScreenTransition.progressProvider,
                    phaseProvider = videoCardDepthBackgroundState.phaseProvider,
                    gestureProvider = {
                        videoCardDepthBackgroundState.isReturnGestureInProgressProvider() ||
                            videoCardDepthBackgroundState.isGestureRestoreInProgressProvider()
                    },
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (suspendInlineTreeForFullscreen) {
                                // 保持父级固定约束尺寸，避免 layout(0, 0) 被 fillMaxSize 的
                                // apparentToRealOffset 居中推到 (+W/2, +H/2) 污染内联几何。
                                Modifier
                                    .layout { _, constraints ->
                                        layout(constraints.minWidth, constraints.minHeight) {}
                                    }
                                    .clearAndSetSemantics { }
                            } else if (mountTopLevelFullscreenHost) {
                                Modifier.clearAndSetSemantics { }
                            } else {
                                Modifier
                            },
                        )
                        .then(wholeCardReturn.modifier),
                ) {
                    val latestMountTopLevelFullscreenHost = rememberUpdatedState(mountTopLevelFullscreenHost)
                    val inlineGuardedPlayerContent: @Composable (ContinuousPlayerHostLayout) -> Unit = remember(continuousPlayerContent) {
                        { hostLayout ->
                            if (!latestMountTopLevelFullscreenHost.value) {
                                continuousPlayerContent(hostLayout)
                            }
                        }
                    }
                    val continuousPlayerSlot = rememberVideoDetailTabletPlayerContent(
                        continuousPlayerContent = inlineGuardedPlayerContent,
                        continuousPlayerUnitState = continuousPlayerUnitState,
                        largeScreenGeometry = largeScreenGeometry,
                        largeScreenTransition = largeScreenTransition,
                        videoCardDepthBackgroundState = videoCardDepthBackgroundState,
                        returnMediaGeometry = playerHandlesAndQueue.returnMediaGeometry,
                        largeScreenInWindowFullscreenMotion = largeScreenInWindowFullscreenMotion,
                        fullscreenMotion = fullscreenMotion,
                        entryOwnsMiuixCardTransition = transitionState.entryOwnsMiuixCardTransition,
                        isCommittedCardReturn = isCommittedCardReturn,
                        residentCoverSource = residentCoverSource,
                        isInitialEntryVideo = currentBvid == bvid,
                        uiStateHandle = uiStateHandle,
                        autoPlayOnOpen = autoPlayOnOpenEnabledState,
                        playerEntryMediaReady = playerEntryMediaReady,
                        entryFirstFrameReveal = entryFirstFrameReveal,
                        tabletStatusBarBackdrop = tabletStatusBarBackdrop,
                    )
                    //  📐 [大屏适配] 根据设备类型选择布局
                    if (retainedInlineUseTabletLayout) {
                        VideoDetailTabletLayoutHost(
                            scroll = TabletDetailScroll(
                                currentBvid, playbackTargetCid, collapseState, commentListState,
                                isPlaybackPaused, isFullscreenMode || isPortraitFullscreen || isPipMode,
                                collapsedPlayerMoreSource,
                                onMore = { collapsedPlayerMoreRequested = true },
                            ),
                            shouldAvoidHinge = appWindowAdaptiveInfo.shouldAvoidHinge,
                            playerState = playerState,
                            uiState = uiState,
                            detailContentState = detailContentState,
                            commentStateHandle = commentStateHandle,
                            engagementState = engagementState,
                            subReplyStateHandle = subReplyStateHandle,
                            downloadProgress = downloadProgress,
                            commentMemberDecorationsEnabled = detailSettingsState.commentMemberDecorationsEnabledHandle.value,
                            playbackActions = playbackActions,
                            engagementActions = engagementActions,
                            commentActions = commentActions,
                            configuration = configuration,
                            isVerticalVideo = isVerticalVideo,
                            sleepTimerMinutes = sleepTimerMinutes,
                            viewPoints = playerHandlesAndQueue.viewPointsHandle.value,
                            pbpProgressData = playerHandlesAndQueue.pbpProgressDataHandle.value.takeIf { playerHandlesAndQueue.progressPeakDanmakuEnabledHandle.value },
                            bvid = bvid,
                            danmakuManager = sharedDanmakuManager,
                            coverUrl = coverUrl,
                            onBack = handlePlayerBack,
                            onUpClick = navigateToUserSpaceFromVideo,
                            onNavigateToAudioMode = {
                                viewModel.setAudioMode(true)
                                presentationState.markNavigatingToAudioMode()
                                onNavigateToAudioMode()
                            },
                            onToggleFullscreen = { toggleFullscreen() },
                            onPortraitFullscreen = {
                                if (allowStandalonePortraitExperience) {
                                    if (!isPortraitFullscreen) {
                                        enterPortraitFullscreen()
                                    } else {
                                        exitPortraitToDetail()
                                    }
                                }
                            },
                            isInPipMode = isPipMode,
                            onPipClick = handlePipClick,
                            isPortraitFullscreen = isPortraitFullscreen,
                            onHomeClick = {
                                handleTopBarAction(resolveVideoDetailTopBarAction(isHomeButton = true))
                            },
                            currentCodec = playerHandlesAndQueue.codecPreferenceHandle.value,
                            onCodecChange = { viewModel.setVideoCodec(it) },
                            currentSecondCodec = playerHandlesAndQueue.secondCodecPreferenceHandle.value,
                            onSecondCodecChange = { viewModel.setVideoSecondCodec(it) },
                            currentAudioQuality = playerHandlesAndQueue.audioQualityPreferenceHandle.value,
                            onAudioQualityChange = { viewModel.setAudioQuality(it) },
                            transitionEnabled = detailChildTransitionEnabled,
                            onRelatedVideoClick = navigateToRelatedVideo,
                            onBgmClick = onBgmClick,
                            showUpBadge = homeUpBadgesVisibleState.value,
                            onSearchKeywordClick = navigateToSearchKeywordFromVideo,
                            onOpenBilibiliLink = onOpenBilibiliLink,
                            currentPlayMode = playerHandlesAndQueue.currentPlayMode,
                            forceCoverOnlyOnReturn = forceCoverOnlyForLiveSafeReturn,
                            predictiveBackCancelRecoveryGeneration = predictiveBackCancelRecoveryGeneration,
                            liveSurfaceCardTransitionEnabled = liveSurfaceCardTransitionEnabled,
                            isPlayerSurfaceReady = isPlayerSurfaceReady,
                            primaryContentReady = entryMotionState.isTransitionFinished,
                            commentsContentReady = entryCommentsReady,
                            relatedContentReady = entryRelatedReady,
                            headerSettings = detailSettingsState.headerSettingsHandle.value,
                            videoNoteDefaultCollapsed = detailSettingsState.headerSettingsHandle.value?.noteDefaultCollapsed ?: true,
                            externalQueueTitle = playerHandlesAndQueue.externalPlaylistQueueTitle,
                            externalQueueContent = if (playerHandlesAndQueue.shouldShowExternalPlaylistQueueBar) {
                                {
                                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                        ExternalPlaylistQueueSheetContent(
                                            title = playerHandlesAndQueue.externalPlaylistQueueTitle,
                                            playlist = playerHandlesAndQueue.playlistItems,
                                            currentIndex = playerHandlesAndQueue.playlistCurrentIndex,
                                            listMaxHeight = maxHeight,
                                            bottomSpacerHeight = 12.dp,
                                            modifier = Modifier.fillMaxSize(),
                                            showDismissButton = false,
                                            onVideoSelected = ::selectQueueItem,
                                            onDismiss = {},
                                        )
                                    }
                                }
                            } else null,
                            playerContent = continuousPlayerSlot,
                            transitionChromeAlphaProvider = {
                                minOf(
                                    videoCardDetailChromeAlphaProvider(),
                                    largeScreenInWindowFullscreenMotion.exitChromeAlpha(),
                                )
                            },
                            transitionBackdropAlphaProvider = {
                                largeScreenInWindowFullscreenMotion.exitBackdropAlpha()
                            },
                            wallpaperCardBackingAlpha = wallpaperCardBackingAlpha,
                        )
                        if (tabletStatusBarBackdrop != null) {
                            LargeScreenVideoStatusBarBackdrop(
                                state = tabletStatusBarBackdrop,
                                geometry = largeScreenGeometry,
                                bvid = currentBvid,
                                modifier = Modifier.align(Alignment.TopCenter)
                                    .videoDetailTransitionChrome {
                                        minOf(
                                            videoCardDetailChromeAlphaProvider(),
                                            largeScreenInWindowFullscreenMotion.exitChromeAlpha(),
                                        )
                                    },
                            )
                        }
                    } else {
                        VideoDetailPhoneInlineLayout(
                            params = VideoDetailPhoneInlineLayoutParams(
                                collapseState = collapseState,
                                context = context,
                                configuration = configuration,
                                viewModel = viewModel,
                                bvid = bvid,
                                currentBvid = currentBvid,
                                playbackTargetCid = playbackTargetCid,
                                statusBarCid = statusBarCid,
                                uiState = uiState,
                                uiStateHandle = uiStateHandle,
                                detailContentState = detailContentState,
                                commentStateHandle = commentStateHandle,
                                engagementState = engagementState,
                                playerState = playerState,
                                presentationState = presentationState,
                                displayContext = displayContext,
                                effectiveLayoutWidthDp = effectiveLayoutWidthDp,
                                effectiveLayoutHeightDp = effectiveLayoutHeightDp,
                                systemBarsVisibilityPolicy = systemBarsVisibilityPolicy,
                                isPlaybackPaused = isPlaybackPaused,
                                selectedVideoContentTabIndex = selectedVideoContentTabIndex,
                                subReplyVisible = subReplyVisible,
                                subReplyCoveredBlurProgress = subReplyCoveredBlurProgress,
                                isVerticalVideo = isVerticalVideo,
                                useOfficialInlinePortraitDetailExperience = useOfficialInlinePortraitDetailExperience,
                                suppressPhoneDetailBodyForDirectPortrait = suppressPhoneDetailBodyForDirectPortrait,
                                isFullscreenMode = isFullscreenMode,
                                phoneFullscreenInSameParentActive = phoneFullscreenInSameParentActive,
                                isLandscape = isLandscape,
                                isPortraitFullscreen = isPortraitFullscreen,
                                isPipMode = isPipMode,
                                useTabletLayout = useTabletLayout,
                                portraitFullscreenGeometry = portraitFullscreenGeometry,
                                portraitFullscreenMotion = activePortraitInWindowFullscreenMotion,
                                phoneLandscapeRotationState = phoneLandscapeRotationState,
                                largeScreenGeometry = if (usesLargeScreenFullscreenHost) largeScreenGeometry else null,
                                largeScreenFullscreenMotion = fullscreenMotion,
                                videoCardTransitionDensity = videoCardTransitionDensity,
                                returnMediaGeometry = playerHandlesAndQueue.returnMediaGeometry,
                                introListState = introListState,
                                commentListState = commentListState,
                                videoContentPagerState = videoContentPagerState,
                                onCommentThreadPlayerScrollConnectionChange = { commentThreadPlayerScrollConnection = it },
                                currentCommentThreadPlayerScrollConnectionProvider = { commentThreadPlayerScrollConnection },
                                isExitTransitionInProgress = transitionState.isExitTransitionInProgress,
                                isCommittedCardReturn = isCommittedCardReturn,
                                keepLoadedContentForBackPreview = keepLoadedContentForBackPreview,
                                hasCommittedRelatedVideoNavigation = hasCommittedRelatedVideoNavigation,
                                isOrientationOwner = isOrientationOwner,
                                detailShellSharedBoundsEnabled = transitionState.detailShellSharedBoundsEnabled,
                                sharedBoundsActive = transitionState.sharedBoundsActive,
                                liveReturnMorph = liveReturnMorph,
                                entryOwnsMiuixCardTransition = transitionState.entryOwnsMiuixCardTransition,
                                videoCardDepthBackgroundState = videoCardDepthBackgroundState,
                                onPlayerChromeCollapsedByScrollChange = { playerChromeCollapsedByScroll = it },
                                sortPreferenceScope = detailSettingsState.sortPreferenceScope,
                                sourceRouteForSharedElement = sourceRouteForSharedElement,
                                activeVideoSharedTransitionVisualSpec = activeVideoSharedTransitionVisualSpec,
                                detailChildTransitionEnabled = detailChildTransitionEnabled,
                                videoSharedPlaybackIntent = videoSharedPlaybackIntent,
                                forceCoverOnlyForReturn = forceCoverOnlyForReturn,
                                homeSharedTransitionMotionSpec = homeSharedTransitionMotionSpec,
                                useReturningVideoDetailVisualState = useReturningVideoDetailVisualState,
                                residentCoverSource = residentCoverSource,
                                immersiveVideoPageStatusBar = immersiveVideoPageStatusBar,
                                scopedHeroDriver = scopedHeroDriver,
                                entryHeroDriver = entryHeroDriver,
                                transitionEnabled = transitionEnabled,
                                deferInlinePlayerHost = deferInlinePlayerHost,
                                autoPlayOnOpenEnabledState = autoPlayOnOpenEnabledState,
                                playerEntryMediaReady = playerEntryMediaReady,
                                deferVideoDetailEntryContent = deferVideoDetailEntryContent,
                                shellSharedBoundsLikely = shellSharedBoundsLikely,
                                detailTransitionProgress = transitionState.progress,
                                hasResidentReturnCover = hasResidentReturnCover,
                                progressiveResidentCoverReturn = progressiveResidentCoverReturn,
                                hasRenderedFirstFrameForReturn = hasRenderedFirstFrameForReturn,
                                entryFirstFrameReveal = entryFirstFrameReveal,
                                continuousPlayerProgress = continuousPlayerProgress,
                                continuousFullscreenTransitionEnabled = continuousFullscreenTransitionEnabled,
                                isContinuousPlayerMorphing = isContinuousPlayerMorphing,
                                continuousPlayerPhase = continuousPlayerPhase,
                                videoPlayerRootBottomPx = playerHandlesAndQueue.videoPlayerRootBottomPx,
                                videoPlayerBounds = playerHandlesAndQueue.videoPlayerBounds,
                                onDecodedResidentReturnCover = { hasDecodedResidentReturnCover = true },
                                continuousPlayerContent = inlineGuardedPlayerContent,
                                inlinePlayerAlpha = inlinePlayerAlpha,
                                inlinePlayerScale = inlinePlayerScale,
                                fullscreenPlayerUnitState = continuousPlayerUnitState,
                                darkStatusBarIcons = darkStatusBarIcons,
                                videoCardDetailChromeAlphaProvider = videoCardDetailChromeAlphaProvider,
                                miuixVisualAssetsActive = miuixVisualAssetsActive,
                                handlePlayerBack = handlePlayerBack,
                                handleTopBarAction = handleTopBarAction,
                                onRequestCollapsedPlayerMore = { collapsedPlayerMoreRequested = true },
                                collapsedPlayerMoreSource = collapsedPlayerMoreSource,
                                wallpaperCardBackingAlpha = wallpaperCardBackingAlpha,
                                detailInfoRevealProgress = entryMotionState.detailInfoRevealProgress,
                                suppressEnterFadeAfterBackPreview = transitionState.suppressEnterFadeAfterBackPreview,
                                isQuickReturningFromDetail = isQuickReturningFromDetail,
                                isReturningFromDetail = isReturningFromDetail,
                                navigationOwnsEntryMotion = entryMotionState.navigationOwnsEntryMotion,
                                isTransitionFinished = entryMotionState.isTransitionFinished,
                                entryRelatedReady = entryRelatedReady,
                                headerSettings = detailSettingsState.headerSettingsHandle.value,
                                detailRelatedVisibility = resolveDetailRelatedVisibility(
                                    detailSettingsState.headerSettingsHandle.value?.showRelatedVideos,
                                ),
                                detachSecondaryContentForReturn = detachSecondaryContentForReturn,
                                homeSettings = detailSettingsState.homeSettingsHandle.value,
                                commentMemberDecorationsEnabled = detailSettingsState.commentMemberDecorationsEnabledHandle.value,
                                playbackActions = playbackActions,
                                engagementActions = engagementActions,
                                commentActions = commentActions,
                                hazeState = detailSettingsState.hazeState,
                                entryBodyPlaced = entryBodyPlaced,
                                showCommentInput = detailSettingsState.showCommentInputHandle.value,
                                showFavoriteFolderDialog = detailSettingsState.showFavoriteFolderDialogHandle.value,
                                downloadProgress = downloadProgress,
                                effectiveDanmakuEnabledForDetail = (detailSettingsState.headerSettingsHandle.value?.danmakuEnabled == true) &&
                                    !shouldPauseHideDanmakuForReturnBudget(returnVisualBudget),
                                sharedDanmakuManager = sharedDanmakuManager,
                                onBgmClick = onBgmClick,
                                homeUpBadgesVisible = homeUpBadgesVisibleState.value,
                                isVideoPlaying = isVideoPlaying,
                                openFavoriteFolders = openFavoriteFolders,
                                navigateToUserSpaceFromVideo = navigateToUserSpaceFromVideo,
                                navigateToRelatedVideo = navigateToRelatedVideo,
                                openCommentUrl = openCommentUrl,
                                navigateToSearchKeywordFromVideo = navigateToSearchKeywordFromVideo,
                                onOpenBilibiliLink = onOpenBilibiliLink,
                                externalPlaylistQueueTitle = playerHandlesAndQueue.externalPlaylistQueueTitle,
                                shouldShowExternalPlaylistQueueBar = playerHandlesAndQueue.shouldShowExternalPlaylistQueueBar,
                                playlistItems = playerHandlesAndQueue.playlistItems,
                                onShowExternalPlaylistQueueSheet = { showExternalPlaylistQueueSheetState.value = true },
                            ),
                        )
                    }  // Phone layout
                }  // Inline viewport
            }  // Inline CompositionLocalProvider

            // 顶层：平板分栏 / 折痕分屏的全屏 / PiP 播放宿主，唯一挂载 movableContentOf 播放器。
            // 手机单列非折痕全屏留在 VideoDetailPhoneInlineLayout 同父容器内，不跨父节点搬运 AndroidView。
            if (mountTopLevelFullscreenHost) {
                if (fullscreenOccludingHingePresent) {
                    com.android.purebilibili.core.ui.adaptive.AppHingePaneLayout(
                        modifier = Modifier.fillMaxSize().background(Color.Black),
                        primaryContent = {
                            val fullscreenViewportWidthState = remember { mutableStateOf(effectiveLayoutWidthDp.dp) }
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .onSizeChanged { size ->
                                        if (size.width > 0) {
                                            val measuredWidth = with(fullscreenDensity) { size.width.toDp() }
                                            if (kotlin.math.abs(measuredWidth.value - fullscreenViewportWidthState.value.value) > 0.5f) {
                                                fullscreenViewportWidthState.value = measuredWidth
                                            }
                                        }
                                    }
                                    .largeScreenFullscreenEnterLayer(
                                        state = largeScreenInWindowFullscreenMotion,
                                        inlineBoundsProvider = { largeScreenGeometry.playerBoundsInRoot },
                                    ),
                            ) {
                                CompositionLocalProvider(
                                    LocalLargeScreenInWindowFullscreenMotion provides fullscreenMotion,
                                ) {
                                    continuousPlayerContent(
                                        ContinuousPlayerHostLayout(
                                            modifier = Modifier.fillMaxSize(),
                                            viewportWidth = effectiveLayoutWidthDp.dp,
                                            viewportWidthProvider = { fullscreenViewportWidthState.value },
                                            alpha = continuousPlayerUnitState,
                                            scale = continuousPlayerUnitState,
                                            isFullscreen = true,
                                        )
                                    )
                                }
                            }
                        },
                    )
                } else {
                    val fullscreenViewportWidthState = remember { mutableStateOf(effectiveLayoutWidthDp.dp) }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .onSizeChanged { size ->
                                if (size.width > 0) {
                                    val measuredWidth = with(fullscreenDensity) { size.width.toDp() }
                                    if (kotlin.math.abs(measuredWidth.value - fullscreenViewportWidthState.value.value) > 0.5f) {
                                        fullscreenViewportWidthState.value = measuredWidth
                                    }
                                }
                            }
                            .largeScreenFullscreenEnterLayer(
                                state = largeScreenInWindowFullscreenMotion,
                                inlineBoundsProvider = { largeScreenGeometry.playerBoundsInRoot },
                            ),
                    ) {
                        CompositionLocalProvider(
                            LocalLargeScreenInWindowFullscreenMotion provides fullscreenMotion,
                        ) {
                            continuousPlayerContent(
                                ContinuousPlayerHostLayout(
                                    modifier = Modifier.fillMaxSize(),
                                    viewportWidth = effectiveLayoutWidthDp.dp,
                                    viewportWidthProvider = { fullscreenViewportWidthState.value },
                                    alpha = continuousPlayerUnitState,
                                    scale = continuousPlayerUnitState,
                                    isFullscreen = true,
                                )
                            )
                        }
                    }
                }
            }
            if (fullscreenHostActive) {
                val success = landscapeCommentContent
                if (landscapeCommentPanelVisible && success != null) {
                    VideoDetailLandscapeCommentPanelHost(
                        success = success,
                        playerState = playerState,
                        commentStateHandle = commentStateHandle,
                        subReplyStateHandle = subReplyStateHandle,
                        landscapeCommentListState = landscapeCommentListState,
                        commentMemberDecorationsEnabled = detailSettingsState.commentMemberDecorationsEnabledHandle.value,
                        commentActions = commentActions,
                        playbackActions = playbackActions,
                        navigateToUserSpaceFromVideo = navigateToUserSpaceFromVideo,
                        openCommentUrl = openCommentUrl,
                        isOnLeft = landscapeCommentPanelOnLeft,
                        closeProgress = landscapeCommentCloseProgress,
                        screenWidthDp = effectiveLayoutWidthDp.toInt(),
                        onDismiss = {
                            commentActions.closeSubReply()
                            landscapeCommentPanelVisible = false
                        },
                        onSwitchSide = { landscapeCommentPanelOnLeft = !landscapeCommentPanelOnLeft },
                    )
                }
            }
        }
        }
        }
    }

    val routeSheetOverlayContent: @Composable BoxScope.() -> Unit = {
        val engagementState by engagementStateHandle
        VideoDetailPortraitOverlayAdapter(
            uiState = uiState,
            onOpenBilibiliLink = openCommentUrl,
            portraitExperienceEnabled = portraitExperienceEnabled,
            isPortraitFullscreen = isPortraitFullscreen,
            // 竖屏全屏持有时进入系统小窗：保持 pager 挂载以承接播放面，由 pager 隐藏装饰层。
            isInPipMode = isPipMode,
            useOfficialInlinePortraitDetailExperience = useOfficialInlinePortraitDetailExperience,
            isLandscape = isLandscape,
            shouldAnimatePortraitPager = shouldAnimatePortraitPager,
            // 卡片变形先完成落位，再在已稳定的全屏边界挂载竖屏播放层。
            entryTransitionFinished = reuseFromMiniPlayerAtEntry || entryTransitionFinished,
            motionSpec = portraitPagerMotionSpec,
            initialBvidOverride = pendingMainReloadBvidAfterPortrait,
            initialStartPositionMs = portraitSyncSnapshotPositionMs,
            entryCoverUrl = coverUrl,
            playbackViewModel = viewModel,
            engagementViewModel = engagementViewModel,
            sharedPlayer = if (useSharedPortraitPlayer) playerState.player else null,
            useTextureSurfaceForNavigation = liveSurfaceCardTransitionEnabled,
            isPlayerSurfaceReady = isPlayerSurfaceReady,
            portraitFullscreenMotion = activePortraitInWindowFullscreenMotion,
            portraitFullscreenGeometry = portraitFullscreenGeometry,
            onExitFullscreen = {
                hasAutoEnteredPortraitFromRoute = true
                exitPortraitToDetail()
            },
            onHomeClick = {
                isExitingPortraitToHome = true
                presentationState.setPortraitFullscreen(false)
                handleTopBarAction(resolveVideoDetailTopBarAction(isHomeButton = true))
            },
            onVideoChange = { portraitPendingSelectionBvid = it },
            onPlaybackIdentityChange = { updatedBvid, updatedCid, updatedCoverUrl ->
                // This callback follows the shared player's media identity, including the
                // early-switch path used while a swipe is still settling. Keep bvid/cid as one
                // snapshot so system back cannot combine the new video with the old detail cid.
                portraitPendingSelectionBvid = updatedBvid
                portraitSyncSnapshotBvid = updatedBvid
                portraitSyncSnapshotCid = updatedCid
                activePlaybackIdentityRef.bvid = updatedBvid
                activePlaybackIdentityRef.cid = updatedCid
                onPlaybackIdentityChanged(updatedBvid, updatedCid)
                if (updatedCoverUrl.isNotBlank()) {
                    pendingInPageSwitchCoverUrl = updatedCoverUrl
                }
            },
            onProgressUpdate = { updatedBvid, positionMs, updatedCid, updatedCoverUrl ->
                // 竖屏轮询很密；只有身份变化或进度跨过阈值时才写回巨型详情页状态，
                // 避免每 200ms 重组 VideoDetailScreenStateHolder 把主线程打到 ANR。
                val shouldCommit = com.android.purebilibili.feature.video.ui.pager
                    .shouldCommitPortraitProgressToDetailState(
                        previousBvid = portraitSyncSnapshotBvid,
                        previousCid = portraitSyncSnapshotCid,
                        previousPositionMs = portraitSyncSnapshotPositionMs,
                        nextBvid = updatedBvid,
                        nextCid = updatedCid,
                        nextPositionMs = positionMs,
                    )
                if (shouldCommit) {
                    portraitPendingSelectionBvid = updatedBvid
                    portraitSyncSnapshotBvid = updatedBvid
                    portraitSyncSnapshotCid = updatedCid
                    portraitSyncSnapshotPositionMs = positionMs.coerceAtLeast(0L)
                    // 竖屏滑到第 N 个视频时冻结其封面，切回横屏时勿回落到路由首个视频封面。
                    if (updatedCoverUrl.isNotBlank()) {
                        pendingInPageSwitchCoverUrl = updatedCoverUrl
                    }
                    if (shouldMirrorPortraitProgressToMainPlayer) {
                        hasPendingPortraitSync = true
                        if (tryApplyPortraitProgressSync(updatedBvid, portraitSyncSnapshotPositionMs)) {
                            hasPendingPortraitSync = false
                        }
                    }
                }
            },
            onExitSnapshot = { updatedBvid, positionMs, updatedCid, updatedCoverUrl ->
                presentationState.switchVideo(updatedBvid, updatedCid)
                portraitPendingSelectionBvid = updatedBvid
                portraitSyncSnapshotBvid = updatedBvid
                portraitSyncSnapshotCid = updatedCid
                portraitSyncSnapshotPositionMs = positionMs.coerceAtLeast(0L)
                activePlaybackIdentityRef.bvid = updatedBvid
                activePlaybackIdentityRef.cid = updatedCid
                onPlaybackIdentityChanged(updatedBvid, updatedCid)
                pendingMainReloadBvidAfterPortrait = updatedBvid
                if (updatedCoverUrl.isNotBlank()) {
                    pendingInPageSwitchCoverUrl = updatedCoverUrl
                }
                if (shouldMirrorPortraitProgressToMainPlayer) {
                    hasPendingPortraitSync = true
                    if (tryApplyPortraitProgressSync(updatedBvid, portraitSyncSnapshotPositionMs)) {
                        hasPendingPortraitSync = false
                    }
                }
            },
            onSearchClick = {
                hasDeferredPortraitRestoreAfterExternalNavigation =
                    com.android.purebilibili.feature.video.ui.pager
                        .shouldDeferPortraitRestoreUntilForegroundResume(
                            isPortraitFullscreen = isPortraitFullscreen,
                            isExternalNavigation = true,
                        )
                if (com.android.purebilibili.feature.video.ui.pager
                        .shouldExitPortraitForExternalNavigation(isPortraitFullscreen)
                ) {
                    presentationState.setPortraitFullscreen(false)
                }
                navigateToSearchFromVideo()
            },
            onUserClick = { mid ->
                val anchorBvid = portraitPendingSelectionBvid
                    ?: pendingMainReloadBvidAfterPortrait
                    ?: portraitSyncSnapshotBvid
                    ?: (uiState as? VideoPlaybackUiState.Success)?.info?.bvid
                if (!anchorBvid.isNullOrBlank()) {
                    val anchorCid = if (anchorBvid == portraitSyncSnapshotBvid) {
                        portraitSyncSnapshotCid
                    } else {
                        0L
                    }
                    presentationState.switchVideo(anchorBvid, anchorCid)
                    pendingMainReloadBvidAfterPortrait = anchorBvid
                }
                hasDeferredPortraitRestoreAfterExternalNavigation =
                    com.android.purebilibili.feature.video.ui.pager
                        .shouldDeferPortraitRestoreUntilForegroundResume(
                            isPortraitFullscreen = isPortraitFullscreen,
                            isExternalNavigation = true,
                        )
                if (com.android.purebilibili.feature.video.ui.pager
                        .shouldExitPortraitForUserSpaceNavigation(isPortraitFullscreen)
                ) {
                    presentationState.setPortraitFullscreen(false)
                }
                navigateToUserSpaceFromVideo(mid)
            },
        )

        VideoDetailCommonOverlayAdapter(
            interactiveChoicePanel = interactiveChoicePanelHandle.value,
            engagementState = engagementState,
            playbackViewModel = viewModel,
            engagementViewModel = engagementViewModel,
            queueVisible = playerHandlesAndQueue.shouldShowExternalPlaylistQueueBar && showExternalPlaylistQueueSheetState.value,
            queueTitle = playerHandlesAndQueue.externalPlaylistQueueTitle,
            playlist = playerHandlesAndQueue.playlistItems,
            playlistCurrentIndex = playerHandlesAndQueue.playlistCurrentIndex,
            hazeState = detailSettingsState.hazeState,
            queuePresentation = externalPlaylistQueueSheetPresentation,
            onDismissQueue = { showExternalPlaylistQueueSheetState.value = false },
            onVideoSelected = { index, item ->
                showExternalPlaylistQueueSheetState.value = false
                selectQueueItem(index, item)
            },
        )

        val inputOverlayLayoutInfo = VideoDetailInputOverlayAdapter(
            inputState = inputState,
            context = context,
            configuration = configuration,
            viewModel = viewModel,
            commentStateHandle = commentStateHandle,
            showCommentInput = detailSettingsState.showCommentInputHandle.value,
            isLandscape = isLandscape,
            isFullscreenMode = isFullscreenMode,
            isPortraitFullscreen = isPortraitFullscreen,
            videoPlayerRootBottomPx = playerHandlesAndQueue.videoPlayerRootBottomPx,
            hideStatusBars = systemBarsVisibilityPolicy.hideStatusBars,
            currentVideoPositionMsProvider = {
                playerState.player.currentPosition.coerceAtLeast(0L)
            },
        )
        val screenHeightPx = inputOverlayLayoutInfo.screenHeightPx
        val danmakuDialogTopReservePx = inputOverlayLayoutInfo.topReservedPx

        VideoDetailDownloadOverlayAdapter(
            viewModel = viewModel,
            uiState = uiState,
        )

        val successState = uiState as? VideoPlaybackUiState.Success
        DetachedVideoCommentThreadHost(
            threadListModifier = commentThreadPlayerScrollConnection?.let {
                Modifier.nestedScroll(it)
            } ?: Modifier,
            // 横屏全屏时宿主退出，只保留 ViewModel 里的 subReplyState。
            // 早先试过让它留在 composition 里（移到屏幕外），但横屏时父容器高度为 0，
            // 转回竖屏要重新测量好几次（1761→2200→2274），楼中楼会突然变高，
            // 背景模糊也跟着渐入，割裂感比卡顿更明显。
            visible = shouldShowDetachedVideoCommentThreadHost(useTabletLayout = useTabletLayout) &&
                !canShowLandscapeComments,
            // 从横屏恢复时跳过进场动画，直接显示成原来的样子。
            instantRestore = canShowLandscapeComments,
            successState = successState,
            commentStateHandle = commentStateHandle,
            commentViewModel = commentViewModel,
            forceInitialize = shouldForceInitializeDetachedCommentThreadHostForRoute(
                routeCommentRootRpid = openCommentRootRpidFromRoute.takeIf { it > 0L } ?: openCommentTargetRpidFromRoute,
                aid = successState?.info?.aid ?: 0L,
                hasHandledRouteComment = hasHandledCommentRootFromRoute
            ),
            viewModel = viewModel,
            onUpClick = navigateToUserSpaceFromVideo,
            onNavigateToRelatedVideo = { targetVideoId ->
                navigateToRelatedVideo(targetVideoId, null)
            },
            onSearchKeywordClick = navigateToSearchKeywordFromVideo,
            onOpenBilibiliLink = onOpenBilibiliLink,
            screenHeightPx = screenHeightPx,
            topReservedPx = danmakuDialogTopReservePx,
            onTimestampClick = { positionMs ->
                seekPlayerFromUserAction(playerState.player, positionMs)
                commentViewModel.closeSubReply()
            },
            onBackToTop = {
                // 评论区下滑缩小播放器后,一键回顶同时恢复播放器全尺寸。
                collapseState.restoreFromUser()
            },
            onCoveredBlurProgressChange = { progress ->
                subReplyCoveredBlurProgress = progress
            }
        )

        VideoDetailFavoriteFolderOverlayAdapter(
            visible = detailSettingsState.showFavoriteFolderDialogHandle.value,
            viewModel = viewModel,
        )

        VideoDetailFeedbackOverlayAdapter(
            playbackViewModel = viewModel,
            engagementViewModel = engagementViewModel,
            engagementState = engagementState,
            playbackEventState = playbackEventState,
            snackbarHostState = detailSnackbarHostState,
            hazeState = detailSettingsState.hazeState,
            isFullscreenMode = isFullscreenMode,
            isLandscape = isLandscape,
            reducedMotion = isReducedActionMotion,
            http3NoticeEnabled = isVisible && isScreenActive && isVideoPlaying &&
                !isPipMode && !isFullscreenPlayerLocked,
        )

        VideoDetailPlayerSettingsOverlayAdapter(
            context = context,
            viewModel = viewModel,
            isFullscreenMode = isFullscreenMode,
            isPortraitFullscreen = isPortraitFullscreen,
            danmakuManager = danmakuManager,
        )
    }

    // 分屏 / 系统自由小窗的边界由 Android 窗口管理器控制。仅旋转 Compose
    // 根图层不会把任务窗口变成横向矩形，并会让播放器 Surface 与 UI 变换不一致，
    // 导致视频被拉伸；因此窗口内全屏仍使用正常布局，由播放器按视频比例适配窗口。
    val rootCardTransition = com.android.purebilibili.core.ui.transition
        .LocalMiuixVideoCardTransitionState.current
    val parentBackdropRecordingAllowed =
        com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current
    val predictiveBackFrozen =
        com.android.purebilibili.navigation3.LocalVideoDetailPredictiveBackFrozen.current
    val detailBackdropRecordingAllowed by remember(
        parentBackdropRecordingAllowed,
        isTransitionFinished,
        predictiveBackFrozen,
        entryNavigationTransitionScope,
    ) {
        derivedStateOf(structuralEqualityPolicy()) {
            shouldAllowVideoDetailChromeBackdropRecording(
                parentAllowed = parentBackdropRecordingAllowed,
                isTransitionFinished = isTransitionFinished,
                predictiveBackFrozen = predictiveBackFrozen,
                navigationTransitionRunning = entryNavigationTransitionScope?.isRunning == true,
                navigationGestureActive = entryNavigationTransitionScope?.gestureActive == true,
                navigationRemoving = entryNavigationTransitionScope?.isRemoving == true,
            )
        }
    }
    VideoDetailPipPermissionDialog(playerHandlesAndQueue.showPipPermissionDialog)
    val relatedReadingPosition = remember(currentBvid) { RelatedReadingPosition() }
    VideoDetailRelatedCardLayoutProvider(homeSettingsState = detailSettingsState.homeSettingsHandle) {
    androidx.compose.runtime.CompositionLocalProvider(
        LocalIntroReadingPosition provides rememberIntroReadingPosition(currentBvid),
        LocalRelatedReadingPosition provides relatedReadingPosition,
        LocalPlaybackResumeFeedback provides playbackEventState,
        com.android.purebilibili.core.ui.blur.LocalProgressiveBackdropExposed provides
            (com.android.purebilibili.core.ui.blur.LocalProgressiveBackdropExposed.current && !isImmersivePlayback),
        com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed provides
            detailBackdropRecordingAllowed,
        com.android.purebilibili.feature.video.ui.components.LocalDetailSweepAllowed provides
            (isVisible && isScreenActive && isTransitionFinished && !isImmersivePlayback &&
                !isReturnCoverOwnershipSessionActive && !keepLoadedContentForBackPreview),
        com.android.purebilibili.feature.video.ui.components.LocalVideoDetailLoadingTitle provides
            title.takeIf { currentBvid == bvid }.orEmpty(),
        com.android.purebilibili.feature.video.ui.section.LocalUseTabletDanmakuStyle provides useTabletLayout,
        LocalPortraitInWindowFullscreenMotion provides activePortraitInWindowFullscreenMotion,
    ) {
    VideoDetailScreenContent(
        transitionState = transitionState,
        routeSheetMotion = routeSheetMotion,
        // 系统小窗整窗就是播放面，底板与全屏一致用黑色，避免窗口边缘露出页面底色。
        isFullscreenMode = isFullscreenMode || isPipMode,
        backgroundColor = AppSurfaceTokens.background(),
        backgroundAlphaProvider = {
            if (wallpaperCardBackingAlpha != null && !isFullscreenMode && !isPipMode) {
                wallpaperCardBackingAlpha()
            } else if (!rootCardTransition.enabled || rootCardTransition.sourceChromeSnapshot?.isNowPlayingBar != true) {
                1f
            } else if (isCommittedCardReturn &&
                videoCardDepthBackgroundState.phaseProvider() == VideoCardTransitionBackgroundPhase.IDLE
            ) {
                0f
            } else {
                1f - resolveVideoDetailFlyingSourceChromeAlpha(
                    morphDepthProgress = rootCardTransition.progressProvider(),
                    phase = videoCardDepthBackgroundState.phaseProvider(),
                    isReturnGestureInProgress = isCommittedCardReturn && (
                        videoCardDepthBackgroundState.isReturnGestureInProgressProvider() ||
                            videoCardDepthBackgroundState.isGestureRestoreInProgressProvider()
                        ),
                    sourceLayout = rootCardTransition.sourceLayout,
                    isNowPlayingBar = true,
                    isCommittedCardReturn = isCommittedCardReturn,
                )
            }
        },
        modifier = detailShellModifier
            .onGloballyPositioned(portraitFullscreenGeometry::recordRoot)
            .videoInputDiagnostics("detail_root") {
            "fullscreen=$isFullscreenMode portraitFs=$isPortraitFullscreen landscape=$isLandscape " +
                "visible=$isVisible leaving=$useReturningVideoDetailVisualState phase=$continuousPlayerPhase " +
                "tab=${videoContentPagerState.currentPage} introScrolling=${introListState.isScrollInProgress} " +
                "commentScrolling=${commentListState.isScrollInProgress} pagerScrolling=${videoContentPagerState.isScrollInProgress} " +
                "playerBounds=${playerHandlesAndQueue.videoPlayerBounds.value}"
        },
        mainContent = routeSheetMainContent,
        overlayContent = routeSheetOverlayContent,
    )
    }
    }
    }
}

private var activeVideoDetailWindowSessionId: Long = 0L

@Composable
private fun VideoDetailRelatedCardLayoutProvider(
    homeSettingsState: State<com.android.purebilibili.core.store.HomeSettings>,
    content: @Composable () -> Unit,
) {
    val homeFeedCardStyle = homeSettingsState.value.homeFeedCardStyle
    val relatedVideoCardLayout = remember(homeFeedCardStyle) {
        com.android.purebilibili.feature.home.resolveHomeFeedCardLayout(homeFeedCardStyle)
    }
    androidx.compose.runtime.CompositionLocalProvider(
        com.android.purebilibili.feature.video.ui.components.LocalRelatedVideoCardLayout provides relatedVideoCardLayout,
        content = content,
    )
}

@Composable
private fun VideoDetailAutoPortraitEntryEffect(
    autoEnterPortraitFromRoute: Boolean,
    startAudioFromRoute: Boolean,
    portraitExperienceEnabled: Boolean,
    useOfficialInlinePortraitDetailExperience: Boolean,
    widthSizeClass: com.android.purebilibili.core.util.WindowWidthSizeClass,
    isCurrentRouteVideoLoaded: Boolean,
    isVerticalVideo: Boolean,
    isPortraitFullscreen: Boolean,
    hasAutoEnteredPortraitFromRoute: Boolean,
    suppressPortraitAutoEnter: Boolean,
    initialVerticalFromRoute: Boolean,
    directPortraitEntryFromRoute: Boolean,
    directPortraitEntryEnabledState: State<Boolean>,
    onEnterPortraitFullscreen: () -> Unit,
) {
    val directPortraitEntryEnabled = directPortraitEntryEnabledState.value
    LaunchedEffect(
        autoEnterPortraitFromRoute,
        startAudioFromRoute,
        portraitExperienceEnabled,
        useOfficialInlinePortraitDetailExperience,
        widthSizeClass,
        isCurrentRouteVideoLoaded,
        isVerticalVideo,
        isPortraitFullscreen,
        hasAutoEnteredPortraitFromRoute,
        suppressPortraitAutoEnter,
        initialVerticalFromRoute,
        directPortraitEntryFromRoute,
        directPortraitEntryEnabled,
    ) {
        if (
            shouldAutoEnterPortraitFullscreenFromRoute(
                autoEnterPortraitFromRoute = autoEnterPortraitFromRoute,
                startAudioFromRoute = startAudioFromRoute,
                portraitExperienceEnabled = portraitExperienceEnabled,
                useOfficialInlinePortraitDetailExperience = useOfficialInlinePortraitDetailExperience,
                allowStandalonePortraitAutoEnter = !suppressPortraitAutoEnter &&
                    widthSizeClass == com.android.purebilibili.core.util.WindowWidthSizeClass.Compact,
                isCurrentRouteVideoLoaded = isCurrentRouteVideoLoaded,
                isVerticalVideo = isVerticalVideo,
                isPortraitFullscreen = isPortraitFullscreen,
                hasAutoEnteredPortraitFromRoute = hasAutoEnteredPortraitFromRoute,
                initialVerticalFromRoute = initialVerticalFromRoute,
                directPortraitEntryFromRoute = directPortraitEntryFromRoute,
                directPortraitEntryEnabled = directPortraitEntryEnabled,
            )
        ) {
            onEnterPortraitFullscreen()
        }
    }
}

@Composable
private fun VideoDetailDisposeCleanupEffect(
    context: android.content.Context,
    activity: android.app.Activity?,
    window: android.view.Window?,
    miniPlayerManager: MiniPlayerManager?,
    entryRequestedOrientation: Int,
    restoreStatusBar: () -> Unit,
    isNavigatingToAudioModeProvider: () -> Boolean,
    isNavigatingToMiniModeProvider: () -> Boolean,
    isNavigatingToVideoProvider: () -> Boolean,
    preserveLandscapeOnNavigationBackProvider: () -> Boolean,
    onClearPendingTopBarAction: () -> Unit,
    onMarkReturningFromDetail: () -> Unit,
    onClearReturningFromDetail: () -> Unit,
) {
    DisposableEffect(Unit) {
        val windowSessionId = ++activeVideoDetailWindowSessionId
        if (window != null) {
            AppWindowSystemUiController.ensureEdgeToEdge(window)
        }
        onDispose {
            onClearPendingTopBarAction()

            val isNavigatingToAudioMode = isNavigatingToAudioModeProvider()
            val isNavigatingToVideo = isNavigatingToVideoProvider()
            val shouldHandleAsNavigationExit = shouldHandleVideoDetailDisposeAsNavigationExit(
                isNavigatingToAudioMode = isNavigatingToAudioMode,
                isNavigatingToMiniMode = isNavigatingToMiniModeProvider(),
                isMiniModeActive = miniPlayerManager?.isMiniMode == true,
                isChangingConfigurations = activity?.isChangingConfigurations == true,
                isNavigatingToVideo = resolveIsNavigatingToVideoDuringDispose(
                    localNavigatingToVideo = isNavigatingToVideo,
                    managerNavigatingToVideo = miniPlayerManager?.isNavigatingToVideo == true,
                ),
            )
            if (shouldMarkReturningStateOnVideoDetailDispose(shouldHandleAsNavigationExit)) {
                onMarkReturningFromDetail()
            } else {
                onClearReturningFromDetail()
            }

            val deferredWindow = window
            val deferredActivity = activity
            val deferredContext = context
            val deferredShouldHandleAsNavExit = shouldHandleAsNavigationExit
            val deferredShouldRestoreOrientation = !preserveLandscapeOnNavigationBackProvider() &&
                shouldRestoreVideoDetailOrientationOnDispose(
                    isNavigatingToAudioMode = isNavigatingToAudioMode,
                    isChangingConfigurations = activity?.isChangingConfigurations == true,
                    isNavigatingToVideo = resolveIsNavigatingToVideoDuringDispose(
                        localNavigatingToVideo = isNavigatingToVideo,
                        managerNavigatingToVideo = miniPlayerManager?.isNavigatingToVideo == true,
                    ),
                )
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                // 延迟到退出帧之后再修改 Window 属性，避免在返回转场关键帧触发 WMS 同步重排；
                // 若期间已进入新的详情页会话，则跳过清理以免覆盖新页面的常亮/状态栏配置。
                if (activeVideoDetailWindowSessionId == windowSessionId) {
                    val layoutParams = deferredWindow?.attributes
                    if (layoutParams != null &&
                        layoutParams.screenBrightness != WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    ) {
                        layoutParams.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                        deferredWindow.attributes = layoutParams
                    }
                    deferredWindow?.let(AppWindowKeepScreenOnCoordinator::clearIfIdle)
                    restoreStatusBar()
                }
                if (deferredShouldHandleAsNavExit && miniPlayerManager?.isActive != true) {
                    val notificationManager = deferredContext.getSystemService(android.content.Context.NOTIFICATION_SERVICE)
                        as android.app.NotificationManager
                    notificationManager.cancel(1001)
                    notificationManager.cancel(PlaybackService.NOTIFICATION_ID)
                    if (miniPlayerManager?.playbackServiceRequested != true) {
                        try {
                            deferredContext.stopService(
                                android.content.Intent(deferredContext, PlaybackService::class.java)
                            )
                        } catch (_: Exception) {}
                    }
                }
                if (deferredShouldRestoreOrientation) {
                    deferredActivity?.applyPlayerRequestedOrientation(
                        resolveVideoDetailExitRequestedOrientation(
                            originalRequestedOrientation = entryRequestedOrientation,
                        )
                    )
                }
            }
        }
    }
}

@Stable
private class VideoDetailSubtitleOverrideState(
    val displayModeState: MutableState<SubtitleDisplayMode>,
    val manuallyChangedState: MutableState<Boolean>,
)

@Composable
private fun rememberVideoDetailSubtitleOverrideState(
    context: android.content.Context,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    player: androidx.media3.exoplayer.ExoPlayer,
    uiState: VideoPlaybackUiState,
    currentBvid: String,
): VideoDetailSubtitleOverrideState {
    val subtitleAutoPreference by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getSubtitleAutoPreference(context)
    }.collectAsStateWithLifecycle(
        initialValue = SubtitleAutoPreference.OFF,
        lifecycle = lifecycleOwner.lifecycle,
    )
    val subtitleAudioManager = remember {
        context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
    }
    val subtitleAutoModeMuted = remember(player, subtitleAudioManager, currentBvid) {
        val systemMuted = runCatching {
            subtitleAudioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) <= 0
        }.getOrDefault(false)
        systemMuted || player.volume <= 0f
    }
    val subtitlePreferenceSession = remember(uiState, currentBvid, subtitleAutoPreference, subtitleAutoModeMuted) {
        val success = uiState as? VideoPlaybackUiState.Success
        if (success == null) {
            resolveSubtitlePreferenceSession(
                bvid = currentBvid,
                cid = 0L,
                primaryLanguage = null,
                secondaryLanguage = null,
                primaryTrackLikelyAi = false,
                secondaryTrackLikelyAi = false,
                hasPrimaryTrack = false,
                hasSecondaryTrack = false,
                preference = subtitleAutoPreference,
                isMuted = subtitleAutoModeMuted,
            )
        } else {
            val subtitleBelongsToCurrentVideo =
                success.subtitleOwnerBvid == success.info.bvid &&
                    success.subtitleOwnerCid == success.info.cid &&
                    success.info.cid > 0L
            val hasPrimaryTrack = subtitleBelongsToCurrentVideo &&
                (!success.subtitlePrimaryTrackKey.isNullOrBlank() || !success.subtitlePrimaryLanguage.isNullOrBlank())
            val hasSecondaryTrack = subtitleBelongsToCurrentVideo &&
                (!success.subtitleSecondaryTrackKey.isNullOrBlank() || !success.subtitleSecondaryLanguage.isNullOrBlank())
            resolveSubtitlePreferenceSession(
                bvid = success.info.bvid,
                cid = success.info.cid,
                primaryLanguage = success.subtitlePrimaryLanguage,
                secondaryLanguage = success.subtitleSecondaryLanguage,
                primaryTrackLikelyAi = subtitleBelongsToCurrentVideo && success.subtitlePrimaryLikelyAi,
                secondaryTrackLikelyAi = subtitleBelongsToCurrentVideo && success.subtitleSecondaryLikelyAi,
                hasPrimaryTrack = hasPrimaryTrack,
                hasSecondaryTrack = hasSecondaryTrack,
                preference = subtitleAutoPreference,
                isMuted = subtitleAutoModeMuted,
            )
        }
    }
    var subtitlePreferenceSessionKey by rememberSaveable { mutableStateOf<String?>(null) }
    val displayModeState = rememberSaveable { mutableStateOf(SubtitleDisplayMode.OFF) }
    val subtitleVideoCid = (uiState as? VideoPlaybackUiState.Success)?.info?.cid ?: 0L
    val manuallyChangedState = rememberSaveable(currentBvid, subtitleVideoCid) { mutableStateOf(false) }
    LaunchedEffect(subtitlePreferenceSession.key, manuallyChangedState.value) {
        if (!manuallyChangedState.value) {
            displayModeState.value = resolveSubtitleDisplayModePreference(
                previousSessionKey = subtitlePreferenceSessionKey,
                nextSessionKey = subtitlePreferenceSession.key,
                previousMode = displayModeState.value,
                nextInitialMode = subtitlePreferenceSession.initialMode,
            )
        }
        subtitlePreferenceSessionKey = subtitlePreferenceSession.key
    }
    return remember(displayModeState, manuallyChangedState) {
        VideoDetailSubtitleOverrideState(displayModeState, manuallyChangedState)
    }
}

@Composable
private fun VideoDetailInitialPageSwitchEffect(
    uiState: VideoPlaybackUiState,
    viewModel: VideoPlaybackViewModel,
    currentBvid: String,
    playbackTargetCid: Long,
    switchPage: (Int) -> Unit,
) {
    var hasAppliedInitialPageSwitch by remember(currentBvid, playbackTargetCid) { mutableStateOf(false) }
    LaunchedEffect(uiState, currentBvid, playbackTargetCid, hasAppliedInitialPageSwitch) {
        if (hasAppliedInitialPageSwitch) return@LaunchedEffect
        if (viewModel.hasPendingPageSwitch()) return@LaunchedEffect
        val success = uiState as? VideoPlaybackUiState.Success ?: return@LaunchedEffect
        if (!viewModel.isCurrentPlaybackSnapshot(success)) return@LaunchedEffect
        if (success.info.bvid != currentBvid) return@LaunchedEffect

        val targetPageIndex = resolveInitialPageIndex(
            requestedCid = playbackTargetCid,
            currentCid = success.info.cid,
            pages = success.info.pages,
        )
        hasAppliedInitialPageSwitch = true
        if (targetPageIndex != null) {
            switchPage(targetPageIndex)
        }
    }
}

@Composable
private fun VideoDetailInternalBvidSyncEffect(
    uiState: VideoPlaybackUiState,
    viewModel: VideoPlaybackViewModel,
    miniPlayerManager: MiniPlayerManager?,
    presentationState: VideoDetailPresentationState,
    bvid: String,
    currentBvid: String,
    currentBvidCid: Long,
    isPortraitFullscreen: Boolean,
    isVisible: Boolean,
) {
    var lastSyncedTarget by remember { mutableStateOf<Pair<String, Long>?>(null) }
    LaunchedEffect(uiState, currentBvid, currentBvidCid, isPortraitFullscreen, bvid, isVisible) {
        if (!isVisible) return@LaunchedEffect
        if (viewModel.hasPendingPageSwitch()) return@LaunchedEffect
        val success = uiState as? VideoPlaybackUiState.Success ?: return@LaunchedEffect
        if (!viewModel.isCurrentPlaybackSnapshot(success)) return@LaunchedEffect
        val managerBvid = miniPlayerManager?.currentBvid.orEmpty()
        val managerCid = miniPlayerManager?.currentCid ?: 0L
        if (
            miniPlayerManager?.isActive == true &&
            managerBvid.isNotBlank() &&
            managerBvid == success.info.bvid &&
            (managerCid <= 0L || managerCid == success.info.cid) &&
            (currentBvid != managerBvid ||
                (managerCid > 0L && currentBvidCid != managerCid))
        ) {
            presentationState.switchVideo(managerBvid, managerCid)
            return@LaunchedEffect
        }
        if (
            shouldAdoptLoadedCidInsteadOfReloading(
                currentBvid = currentBvid,
                currentBvidCid = currentBvidCid,
                loadedBvid = success.info.bvid,
                loadedCid = success.info.cid,
                availablePageCids = success.info.pages.mapNotNull { it.cid.takeIf { cid -> cid > 0L } },
            )
        ) {
            presentationState.switchVideo(success.info.bvid, success.info.cid)
            return@LaunchedEffect
        }
        if (
            shouldSkipInternalBvidSyncForPlayerInitiatedAdvance(
                loadedBvid = success.info.bvid,
                inPageInitiatedBvid = viewModel.peekInPageInitiatedPlaybackIdentityBvid(),
            )
        ) {
            return@LaunchedEffect
        }
        if (!shouldSyncMainPlayerToInternalBvid(
                isPortraitFullscreen = isPortraitFullscreen,
                routeBvid = bvid,
                currentBvid = currentBvid,
                currentBvidCid = currentBvidCid,
                loadedBvid = success.info.bvid,
                loadedCid = success.info.cid,
            )
        ) {
            lastSyncedTarget = null
            return@LaunchedEffect
        }
        val syncTarget = currentBvid to currentBvidCid
        if (lastSyncedTarget == syncTarget) {
            return@LaunchedEffect
        }
        lastSyncedTarget = syncTarget
        viewModel.loadVideo(
            bvid = currentBvid,
            cid = currentBvidCid.takeIf { it > 0L } ?: 0L,
            autoPlay = resolveAutoPlayOverrideForInternalBvidSync(forceAutoPlay = false),
        )
    }
}

@Composable
private fun VideoDetailCommentInitEffect(
    detailContentState: VideoPlaybackUiState.Success?,
    commentViewModel: VideoCommentViewModel,
    preferredCommentSortModeState: State<CommentSortMode>,
    isVisible: Boolean,
    entryCommentsReady: Boolean,
    openCommentRootRpidFromRoute: Long,
    openCommentTargetRpidFromRoute: Long,
    hasHandledCommentRootFromRoute: Boolean,
    onSelectCommentTab: () -> Unit,
    onMarkCommentRootHandled: (Boolean) -> Unit,
) {
    val preferredCommentSortMode = preferredCommentSortModeState.value
    LaunchedEffect(detailContentState?.info?.aid, preferredCommentSortMode, isVisible, entryCommentsReady) {
        if (!isVisible || !entryCommentsReady) return@LaunchedEffect
        val info = detailContentState?.info ?: return@LaunchedEffect
        commentViewModel.init(
            aid = info.aid,
            upMid = info.owner.mid,
            preferredSortMode = preferredCommentSortMode,
            expectedReplyCount = info.stat.knownReplyCount,
        )
        if (openCommentRootRpidFromRoute > 0L || openCommentTargetRpidFromRoute > 0L) {
            onSelectCommentTab()
            if (!hasHandledCommentRootFromRoute) {
                onMarkCommentRootHandled(
                    commentViewModel.openSubReplyFromRoute(
                        rootReplyId = openCommentRootRpidFromRoute,
                        targetReplyId = openCommentTargetRpidFromRoute,
                    )
                )
            }
        }
    }
}

@Composable
private fun VideoDetailNearbyControlsEffect(
    player: androidx.media3.exoplayer.ExoPlayer,
    uiState: VideoPlaybackUiState,
    currentBvid: String,
    isVisible: Boolean,
    viewModel: VideoPlaybackViewModel,
) {
    val nearbyVideoSuccess = uiState as? VideoPlaybackUiState.Success
    val nearbyVideoCid = nearbyVideoSuccess?.info?.cid ?: 0L
    val nearbySwitchableQualities = remember(
        nearbyVideoSuccess?.switchableQualityIds,
        nearbyVideoSuccess?.qualityIds,
    ) {
        nearbyVideoSuccess?.let { state ->
            state.switchableQualityIds.ifEmpty { state.qualityIds }
        }.orEmpty()
    }
    val nearbyAvailableAudioQualities = remember(nearbyVideoSuccess?.availableAudioQualities) {
        nearbyVideoSuccess?.availableAudioQualities
            ?.map { it.preferenceId }
            ?.filter { it > 0 }
            .orEmpty()
    }
    val nearbyAvailableAudioLangs = remember(nearbyVideoSuccess?.aiAudio) {
        nearbyVideoSuccess?.aiAudio?.items
            ?.mapNotNull { it.langCode.takeIf { code -> code.isNotBlank() } }
            .orEmpty()
    }
    DisposableEffect(
        player,
        currentBvid,
        nearbyVideoCid,
        nearbySwitchableQualities,
        nearbyAvailableAudioQualities,
        nearbyAvailableAudioLangs,
        isVisible,
    ) {
        if (isVisible && currentBvid.isNotBlank() && nearbyVideoCid > 0L) {
            com.android.purebilibili.feature.nearby.NearbyPlaybackBridge.bindVideoControls(
                bvid = currentBvid,
                cid = nearbyVideoCid,
                availableQualityIds = nearbySwitchableQualities,
                player = player,
                onChangeQuality = viewModel::changeQuality,
                availableAudioQualityIds = nearbyAvailableAudioQualities,
                availableAudioLangs = nearbyAvailableAudioLangs,
                onChangeAudioQuality = viewModel::setAudioQuality,
                onChangeAudioLang = viewModel::changeAudioLanguage,
            )
        }
        onDispose {
            com.android.purebilibili.feature.nearby.NearbyPlaybackBridge.unbindVideoControls(player)
        }
    }
}

@Stable
private class VideoDetailSystemBarsState(
    val darkStatusBarIcons: MutableState<Boolean>?,
    val visibilityPolicy: VideoDetailSystemBarsVisibilityPolicy,
    val useTabletPlayerStatusBarBackdrop: Boolean,
)

@Composable
private fun rememberVideoDetailSystemBarsCoordinator(
    view: android.view.View,
    window: android.view.Window?,
    insetsController: WindowInsetsControllerCompat?,
    currentBvid: String,
    statusBarCid: Long,
    playerChromeCollapsedByScroll: Boolean,
    useTabletLayout: Boolean,
    isLandscape: Boolean,
    isFullscreenMode: Boolean,
    isPortraitFullscreen: Boolean,
    isPipMode: Boolean,
    isScreenActive: Boolean,
    immersiveVideoPageStatusBar: Boolean,
    hideGlobalStatusBar: Boolean,
    reapplyGeneration: Int,
): VideoDetailSystemBarsState {
    val backgroundColor = AppSurfaceTokens.background()
    val isLightBackground = remember(backgroundColor) { backgroundColor.luminance() > 0.5f }
    val useCollapsedPlayerChromeAppearance = playerChromeCollapsedByScroll &&
        !(useTabletLayout || isLandscape || isFullscreenMode || isPortraitFullscreen)
    val darkStatusBarIcons = remember(currentBvid, statusBarCid) { mutableStateOf(false) }
        .takeIf {
            immersiveVideoPageStatusBar && isScreenActive && !useTabletLayout && !isLandscape &&
                !isFullscreenMode && !isPortraitFullscreen && !isPipMode && !useCollapsedPlayerChromeAppearance
        }
    val systemBarsVisibilityPolicy = remember(
        isFullscreenMode,
        isPortraitFullscreen,
        immersiveVideoPageStatusBar,
        isPipMode,
        isScreenActive,
        hideGlobalStatusBar,
    ) {
        resolveVideoDetailSystemBarsVisibilityPolicy(
            isFullscreenMode = isFullscreenMode,
            hideVideoPageStatusBar = immersiveVideoPageStatusBar,
            isInPipMode = isPipMode,
            isScreenActive = isScreenActive,
            isPortraitFullscreen = isPortraitFullscreen,
            hideGlobalStatusBar = hideGlobalStatusBar,
        )
    }
    val useTabletPlayerStatusBarBackdrop = immersiveVideoPageStatusBar && useTabletLayout &&
        isScreenActive && !isFullscreenMode && !isPortraitFullscreen && !isPipMode &&
        !systemBarsVisibilityPolicy.hideStatusBars
    val systemBarsApplySpec = remember(
        systemBarsVisibilityPolicy,
        useTabletPlayerStatusBarBackdrop,
        useTabletLayout,
        isLightBackground,
        backgroundColor,
        useCollapsedPlayerChromeAppearance,
    ) {
        resolveVideoDetailSystemBarsApplySpec(
            visibilityPolicy = systemBarsVisibilityPolicy,
            useTabletLayout = useTabletLayout,
            isLightBackground = isLightBackground,
            useCollapsedPlayerChromeAppearance = useCollapsedPlayerChromeAppearance,
            backgroundColor = backgroundColor.toArgb(),
            transparentColor = Color.Transparent.toArgb(),
            blackColor = Color.Black.toArgb(),
            transientBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE,
            useTabletPlayerStatusBarBackdrop = useTabletPlayerStatusBarBackdrop,
        )
    }
    VideoDetailSystemBarsEffect(
        view = view,
        window = window,
        insetsController = insetsController,
        isScreenActive = isScreenActive,
        spec = systemBarsApplySpec,
        reapplyGeneration = reapplyGeneration,
        playerBackdropDarkIcons = darkStatusBarIcons,
    )
    return VideoDetailSystemBarsState(
        darkStatusBarIcons = darkStatusBarIcons,
        visibilityPolicy = systemBarsVisibilityPolicy,
        useTabletPlayerStatusBarBackdrop = useTabletPlayerStatusBarBackdrop,
    )
}

@Composable
private fun VideoDetailFullscreenWindowEffects(
    activity: Activity?,
    displayContext: AppDisplayContext,
    appOrientationPolicy: AppOrientationPolicy,
    usesInWindowFullscreen: Boolean,
    orientationRequestsAllowed: Boolean,
    appWindowAdaptiveInfo: AppWindowAdaptiveInfo,
    playerPresentation: PlayerPresentationPolicy,
    isFullscreenMode: Boolean,
    relatedNavStartInFullscreen: MutableState<Boolean>,
    manualPortraitHoldActiveState: MutableState<Boolean>,
) {
    var manualPortraitHoldActive by manualPortraitHoldActiveState
    // 「下一集 / 相关视频」的导航 lambda 定义在 isFullscreenMode 之前，用 state 桥接，
    // 让它在点击时刻读到最新全屏状态：全屏中 push 新详情页必须继承全屏意图才不会掉出全屏。
    LaunchedEffect(isFullscreenMode) {
        relatedNavStartInFullscreen.value = isFullscreenMode
    }

    var previousDisplayRole by remember {
        mutableStateOf(displayContext.foldableDisplayRole)
    }
    LaunchedEffect(activity, displayContext.foldableDisplayRole, usesInWindowFullscreen, orientationRequestsAllowed) {
        if (!orientationRequestsAllowed) return@LaunchedEffect
        val shouldReleaseLock =
            com.android.purebilibili.core.util.shouldReleaseOrientationLockOnDisplayRoleChange(
                previousRole = previousDisplayRole,
                nextRole = displayContext.foldableDisplayRole,
            )
        if (shouldReleaseLock || usesInWindowFullscreen) {
            manualPortraitHoldActive = false
            activity?.applyPlayerRequestedOrientation(
                requestedOrientation = com.android.purebilibili.core.util.resolveAppBaseRequestedOrientation(
                    appOrientationPolicy
                ),
                displayContext = displayContext,
            )
        }
        previousDisplayRole = displayContext.foldableDisplayRole
    }
    LaunchedEffect(appWindowAdaptiveInfo, playerPresentation, isFullscreenMode) {
        com.android.purebilibili.core.util.Logger.d(
            "VideoDetailScreen",
            com.android.purebilibili.core.util.formatAppAdaptiveStrategySnapshot(
                appWindowAdaptiveInfo.toAdaptiveStrategySnapshot(
                    playerPresentation = if (playerPresentation.usesInWindowFullscreen) {
                        "in-window(user=${playerPresentation.userFullscreenIntent}," +
                            "fullscreen=$isFullscreenMode)"
                    } else if (
                        isFullscreenMode && playerPresentation.orientationGeneratedFullscreen
                    ) {
                        "orientation-generated"
                    } else if (isFullscreenMode) {
                        "user-fullscreen"
                    } else {
                        "inline"
                    },
                )
            ),
        )
    }
}

@Composable
private fun VideoDetailFullscreenLifecycleEffects(
    isImmersivePlayback: Boolean,
    latestOnImmersivePlaybackChangedState: State<(Boolean) -> Unit>,
    isFullscreenMode: Boolean,
    userRequestedFullscreen: Boolean,
    isOrientationDrivenFullscreen: Boolean,
    knownVerticalVideo: Boolean?,
    fullscreenRequestState: MutableState<VideoDetailFullscreenRequest>,
    preserveCurrentFrameOnFullscreenChangeState: MutableState<Boolean>,
) {
    val latestOnImmersivePlaybackChanged by latestOnImmersivePlaybackChangedState
    var fullscreenRequest by fullscreenRequestState
    var preserveCurrentFrameOnFullscreenChange by preserveCurrentFrameOnFullscreenChangeState
    // 回调更新不代表退出沉浸播放；只有播放状态变化或详情销毁才交接占屏请求。
    DisposableEffect(isImmersivePlayback) {
        latestOnImmersivePlaybackChanged(isImmersivePlayback)
        onDispose { latestOnImmersivePlaybackChanged(false) }
    }
    LaunchedEffect(fullscreenRequest, knownVerticalVideo) {
        if (fullscreenRequest == VideoDetailFullscreenRequest.SingleVideoPortrait &&
            knownVerticalVideo == false
        ) {
            fullscreenRequest = VideoDetailFullscreenRequest.Default
        }
    }
    ManualFullscreenRequestLifecycleEffect(
        manualFullscreenRequested = userRequestedFullscreen,
        isFullscreenMode = isFullscreenMode,
        requestEnvironmentKey = isOrientationDrivenFullscreen,
        onReleaseManualFullscreenRequest = { fullscreenRequest = VideoDetailFullscreenRequest.None }
    )
    LaunchedEffect(isFullscreenMode) {
        if (preserveCurrentFrameOnFullscreenChange) {
            preserveCurrentFrameOnFullscreenChange = false
        }
    }
}

@Composable
private fun VideoDetailDecodedVerticalSyncEffect(
    playerState: VideoPlayerState,
    detailInfo: ViewInfo?,
    decodedPlayerVerticalState: MutableState<Boolean?>,
) {
    val decoded by playerState.decodedOrientation.collectAsStateWithLifecycle()
    LaunchedEffect(playerState, decoded, detailInfo, decodedPlayerVerticalState) {
        val orientation = decoded?.takeIf { it.matches(detailInfo) }
        decodedPlayerVerticalState.value = orientation?.vertical
        if (orientation != null && orientation.isPrimaryPage(detailInfo)) {
            VideoRepository.updateCachedVerticalFlag(orientation.bvid, orientation.vertical)
        }
    }
}

@Composable
private fun VideoDetailPipModeEffects(
    presentationState: VideoDetailPresentationState,
    isInPipMode: Boolean,
    subReplyVisibleState: State<Boolean>,
    onCloseSubReply: () -> Unit,
) {
    val isPipMode by presentationState.pipModeState
    val subReplyVisible by subReplyVisibleState
    var previousPipMode by remember { mutableStateOf(isInPipMode) }
    LaunchedEffect(isInPipMode) { presentationState.syncPipMode(isInPipMode) }
    LaunchedEffect(isPipMode, subReplyVisible) {
        val shouldDismissThreadDetail = shouldDismissCommentThreadDetailForPip(
            wasInPipMode = previousPipMode,
            isInPipMode = isPipMode,
            subReplyVisible = subReplyVisible
        )
        previousPipMode = isPipMode
        if (shouldDismissThreadDetail) {
            onCloseSubReply()
        }
    }
}

private fun applyVideoDetailContinuousFullscreenDecision(
    decision: ContinuousPlayerTransitionDecision,
    continuousPlayerPhaseState: MutableState<ContinuousPlayerTransitionPhase>,
    fullscreenRequestState: MutableState<VideoDetailFullscreenRequest>,
    manualPortraitHoldActiveState: MutableState<Boolean>,
    orientationRequestsAllowed: Boolean,
    activity: Activity?,
    displayContext: AppDisplayContext,
    fullscreenMode: FullscreenMode,
    systemAutoRotateEnabled: Boolean,
    appOrientationPolicy: AppOrientationPolicy,
    onOrientationApplied: ((Int) -> Unit)? = null,
    preferJumpcutRotationAnimation: Boolean = false,
    exactLandscapeOrientationOverride: Int? = null,
) {
    var continuousPlayerPhase by continuousPlayerPhaseState
    var fullscreenRequest by fullscreenRequestState
    var manualPortraitHoldActive by manualPortraitHoldActiveState
    com.android.purebilibili.core.util.Logger.d("VideoReturnWork") {
        "monotonic_ns=${System.nanoTime()} stage=fullscreen_request from=$continuousPlayerPhase " +
            "to=${decision.phase} orientation=${decision.orientationRequest} allowed=$orientationRequestsAllowed"
    }
    continuousPlayerPhase = decision.phase
    if (!orientationRequestsAllowed) return
    when (decision.orientationRequest) {
        ContinuousPlayerOrientationRequest.None -> Unit
        ContinuousPlayerOrientationRequest.Landscape -> {
            fullscreenRequest = VideoDetailFullscreenRequest.Default
            manualPortraitHoldActive = false
            val targetOrientation = exactLandscapeOrientationOverride
                ?: resolvePhoneFullscreenEnterOrientation(
                    fullscreenMode = fullscreenMode,
                    isVerticalVideo = false,
                )
                ?: ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            if (activity?.applyPlayerRequestedOrientation(
                    requestedOrientation = targetOrientation,
                    displayContext = displayContext,
                    preferJumpcutRotationAnimation = preferJumpcutRotationAnimation,
                ) == true
            ) {
                onOrientationApplied?.invoke(targetOrientation)
            }
        }
        ContinuousPlayerOrientationRequest.Portrait -> {
            fullscreenRequest = VideoDetailFullscreenRequest.None
            if (shouldHoldPortraitAfterPhoneExit(appOrientationPolicy, systemAutoRotateEnabled)) {
                manualPortraitHoldActive = true
                if (activity?.applyPlayerRequestedOrientation(
                        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                        displayContext = displayContext,
                    ) == true
                ) {
                    onOrientationApplied?.invoke(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
                }
            } else {
                manualPortraitHoldActive = false
                val exitOrientation = com.android.purebilibili.core.util.resolveAppBaseRequestedOrientation(
                    appOrientationPolicy
                )
                if (activity?.applyPlayerRequestedOrientation(
                        requestedOrientation = exitOrientation,
                        displayContext = displayContext,
                    ) == true
                ) {
                    onOrientationApplied?.invoke(
                        if (exitOrientation == ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        } else {
                            exitOrientation
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoDetailContinuousFullscreenEffects(
    continuousFullscreenTransitionEnabled: Boolean,
    continuousPlayerPhaseState: MutableState<ContinuousPlayerTransitionPhase>,
    continuousPlayerProgress: Animatable<Float, AnimationVector1D>,
    isLandscape: Boolean,
    isFullscreenMode: Boolean,
    isPortraitFullscreenState: State<Boolean>,
    isOrientationDrivenFullscreen: Boolean,
    orientationRequestsAllowed: Boolean,
    activity: Activity?,
    displayContext: AppDisplayContext,
    fullscreenRequestState: MutableState<VideoDetailFullscreenRequest>,
    manualPortraitHoldActiveState: MutableState<Boolean>,
    applyContinuousPlayerDecision: (ContinuousPlayerTransitionDecision) -> Unit,
) {
    val isPortraitFullscreen by isPortraitFullscreenState
    var continuousPlayerPhase by continuousPlayerPhaseState
    var fullscreenRequest by fullscreenRequestState
    var manualPortraitHoldActive by manualPortraitHoldActiveState
    val fullscreenDiagnosticState = remember {
        object {
            var last: String? = null
        }
    }
    SideEffect {
        if (com.android.purebilibili.core.util.Logger.areVerboseRuntimeLogsEnabled()) {
            val detail = "phase=$continuousPlayerPhase landscape=$isLandscape fullscreen=$isFullscreenMode " +
                "continuous=$continuousFullscreenTransitionEnabled"
            if (detail != fullscreenDiagnosticState.last) {
                fullscreenDiagnosticState.last = detail
                com.android.purebilibili.core.util.Logger.d("VideoReturnWork",
                    "monotonic_ns=${System.nanoTime()} stage=fullscreen_state $detail")
            }
        }
    }

    LaunchedEffect(
        continuousFullscreenTransitionEnabled,
        continuousPlayerPhase,
        isLandscape,
        isFullscreenMode,
        isPortraitFullscreen,
    ) {
        // The portrait pager owns the surface and orientation. Keep the landscape host
        // collapsed even while Configuration still reports its previous landscape bounds.
        if (isPortraitFullscreen) {
            fullscreenRequest = VideoDetailFullscreenRequest.None
            if (isOrientationDrivenFullscreen && orientationRequestsAllowed) {
                manualPortraitHoldActive = true
                if (activity?.requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
                    activity?.applyPlayerRequestedOrientation(
                        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                        displayContext = displayContext,
                    )
                }
            }
            continuousPlayerProgress.snapTo(0f)
            continuousPlayerPhase = ContinuousPlayerTransitionPhase.AwaitingPortrait
            return@LaunchedEffect
        }
        // 关闭 continuous morph 时同步到真实横屏全屏相位；竖屏同窗全屏保持 Inline/0f，
        // 避免退出竖屏全屏时误触发横屏收起动画并截断内联视口高度。
        if (!continuousFullscreenTransitionEnabled) {
            val settledPhase = resolveSettledContinuousPlayerPhase(
                isFullscreenMode = isFullscreenMode,
                isLandscape = isLandscape,
            )
            val target = if (settledPhase == ContinuousPlayerTransitionPhase.Fullscreen) 1f else 0f
            if (kotlin.math.abs(continuousPlayerProgress.value - target) > 0.001f) {
                continuousPlayerProgress.snapTo(target)
            }
            continuousPlayerPhase = settledPhase
            return@LaunchedEffect
        }
        when {
            // 系统旋进横屏：从 inline/半途相位直接落到全屏高度。
            isLandscape &&
                continuousPlayerPhase != ContinuousPlayerTransitionPhase.Fullscreen &&
                continuousPlayerPhase != ContinuousPlayerTransitionPhase.AwaitingPortrait -> {
                continuousPlayerProgress.snapTo(1f)
                continuousPlayerPhase = ContinuousPlayerTransitionPhase.Fullscreen
            }
            // 自动旋回竖屏也从当前进度收起，与手动退出共用连续过渡。
            // AwaitingLandscape 已请求旋转，但系统窗口方向可能尚未更新，不能提前清理。
            !isLandscape &&
                continuousPlayerPhase == ContinuousPlayerTransitionPhase.Fullscreen -> {
                applyContinuousPlayerDecision(
                    reduceContinuousPlayerTransition(
                        phase = continuousPlayerPhase,
                        event = ContinuousPlayerTransitionEvent.OrientationChanged(false),
                    )
                )
            }
            // 等待横屏期间保留当前播放器尺寸，不再先播放竖屏铺满动画。
            // 初始竖屏观测不代表用户退出，不能误派发成「回竖屏」事件。
            shouldKeepContinuousPlayerEnterPhaseWhilePortrait(
                phase = continuousPlayerPhase,
                isLandscape = isLandscape,
            ) -> Unit
            else -> applyContinuousPlayerDecision(
                reduceContinuousPlayerTransition(
                    phase = continuousPlayerPhase,
                    event = ContinuousPlayerTransitionEvent.OrientationChanged(isLandscape),
                )
            )
        }
    }

    LaunchedEffect(continuousFullscreenTransitionEnabled, continuousPlayerPhase, isPortraitFullscreen) {
        if (!continuousFullscreenTransitionEnabled || isPortraitFullscreen) return@LaunchedEffect
        when (continuousPlayerPhase) {
            ContinuousPlayerTransitionPhase.Collapsing -> {
                val remaining = continuousPlayerProgress.value.coerceIn(0f, 1f)
                continuousPlayerProgress.animateTo(
                    targetValue = 0f,
                    // 系统旋转后立即承接收起，避免慢起步造成第二次停顿。
                    animationSpec = continuityTween(
                        (CONTINUOUS_PLAYER_MORPH_DURATION_MILLIS * remaining)
                            .roundToInt()
                            .coerceAtLeast(1),
                    ),
                )
                applyContinuousPlayerDecision(
                    reduceContinuousPlayerTransition(
                        continuousPlayerPhase,
                        ContinuousPlayerTransitionEvent.CollapseFinished,
                    )
                )
            }
            else -> Unit
        }
    }
}

@Composable
private fun VideoDetailRequestedOrientationEffect(
    autoRotateEnabled: Boolean,
    sensorAutoRotateEnabled: Boolean,
    systemAutoRotateEnabled: Boolean,
    appOrientationPolicy: AppOrientationPolicy,
    horizontalAdaptationEnabled: State<Boolean>,
    fullscreenMode: FullscreenMode,
    singleVideoPortraitFullscreen: Boolean,
    useTabletLayout: Boolean,
    isOrientationDrivenFullscreen: Boolean,
    isFullscreenMode: Boolean,
    orientationPolicyDevice: Boolean,
    isActivityInMultiWindowMode: Boolean,
    isPipModeState: State<Boolean>,
    userRequestedFullscreen: Boolean,
    manualPortraitHoldActiveState: State<Boolean>,
    isVerticalVideo: Boolean,
    isPortraitFullscreenState: State<Boolean>,
    displayContext: AppDisplayContext,
    isLandscape: Boolean,
    isFullscreenPlayerLocked: Boolean,
    orientationRequestsAllowed: Boolean,
    usesInWindowFullscreen: Boolean,
    activity: Activity?,
    windowSizeClass: WindowSizeClass,
    lastPhoneAutoRotateLandscapeAppliedAtMsState: MutableState<Long?>,
    lastPhoneAutoRotatePortraitAppliedAtMsState: MutableState<Long?>,
) {
    val isPortraitFullscreen by isPortraitFullscreenState
    val isPipMode by isPipModeState
    val manualPortraitHoldActive by manualPortraitHoldActiveState
    var lastPhoneAutoRotateLandscapeAppliedAtMs by lastPhoneAutoRotateLandscapeAppliedAtMsState
    var lastPhoneAutoRotatePortraitAppliedAtMs by lastPhoneAutoRotatePortraitAppliedAtMsState
    LaunchedEffect(
        autoRotateEnabled,
        sensorAutoRotateEnabled,
        systemAutoRotateEnabled,
        appOrientationPolicy,
        horizontalAdaptationEnabled.value,
        fullscreenMode,
        singleVideoPortraitFullscreen,
        useTabletLayout,
        isOrientationDrivenFullscreen,
        isFullscreenMode,
        orientationPolicyDevice,
        isActivityInMultiWindowMode,
        isPipMode,
        userRequestedFullscreen,
        manualPortraitHoldActive,
        isVerticalVideo,
        isPortraitFullscreen,
        displayContext,
        isLandscape,
        isFullscreenPlayerLocked,
        orientationRequestsAllowed,
    ) {
        if (!orientationRequestsAllowed || isFullscreenPlayerLocked) return@LaunchedEffect
        if (usesInWindowFullscreen) return@LaunchedEffect
        fun resolveCandidateOrientation(): Int? = resolvePhoneVideoRequestedOrientation(
            autoRotateEnabled = sensorAutoRotateEnabled,
            systemAutoRotateEnabled = systemAutoRotateEnabled,
            fullscreenMode = if (singleVideoPortraitFullscreen) {
                com.android.purebilibili.core.store.FullscreenMode.VERTICAL
            } else {
                fullscreenMode
            },
            isCompactDevice = orientationPolicyDevice,
            isOrientationDrivenFullscreen = isOrientationDrivenFullscreen,
            isFullscreenMode = isFullscreenMode,
            manualFullscreenRequested = userRequestedFullscreen,
            manualPortraitHoldActive = manualPortraitHoldActive,
            isVerticalVideo = isVerticalVideo,
            isPortraitFullscreen = isPortraitFullscreen,
            currentRequestedOrientation = activity?.requestedOrientation,
            isInMultiWindowMode = isActivityInMultiWindowMode,
            isInPictureInPictureMode = isPipMode,
            // 展开态折叠屏也应遵循用户选择的默认全屏方向。
            preferPortraitForFlatFoldable = false,
            preserveExactLandscapeSide = orientationPolicyDevice ||
                appOrientationPolicy == com.android.purebilibili.core.store.AppOrientationPolicy.LOCK_LANDSCAPE,
            isCurrentlyLandscape = isLandscape,
            appOrientationPolicy = appOrientationPolicy,
        )
        val initialRequestedOrientation = resolveCandidateOrientation() ?: return@LaunchedEffect

        val initialNowMs = SystemClock.elapsedRealtime()
        val remainingSettleMs = resolvePhoneAutoRotateRemainingSettleMs(
            candidateOrientation = initialRequestedOrientation,
            lastLandscapeAppliedAtMs = lastPhoneAutoRotateLandscapeAppliedAtMs,
            nowMs = initialNowMs,
            lastPortraitAppliedAtMs = lastPhoneAutoRotatePortraitAppliedAtMs,
        )
        val requestedOrientation = if (remainingSettleMs > 0L) {
            // 若在 500ms 冷却期内发生显式状态变化，等待冷却结束再重读当前方向决策，
            // 避免用延迟前的旧目标覆盖传感器刚落定的精确横屏侧；期间状态变化会自动取消本协程。
            kotlinx.coroutines.delay(remainingSettleMs)
            resolveCandidateOrientation() ?: return@LaunchedEffect
        } else {
            initialRequestedOrientation
        }
        val nowMs = SystemClock.elapsedRealtime()
        val targetToApply = resolvePhoneAutoRotateTargetToApply(
            candidateOrientation = requestedOrientation,
            lastLandscapeAppliedAtMs = lastPhoneAutoRotateLandscapeAppliedAtMs,
            nowMs = nowMs,
            lastPortraitAppliedAtMs = lastPhoneAutoRotatePortraitAppliedAtMs,
        ) ?: return@LaunchedEffect

        val applied = activity?.applyPlayerRequestedOrientation(
            requestedOrientation = targetToApply,
            displayContext = displayContext,
        ) == true
        if (applied) {
            if (targetToApply == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
                lastPhoneAutoRotatePortraitAppliedAtMs = nowMs
                lastPhoneAutoRotateLandscapeAppliedAtMs = null
            } else if (isLandscapeRequestedOrientation(targetToApply)) {
                lastPhoneAutoRotateLandscapeAppliedAtMs = nowMs
                lastPhoneAutoRotatePortraitAppliedAtMs = null
            }
        }
        com.android.purebilibili.core.util.Logger.d(
            "VideoDetailScreen",
            "🔄 Auto-rotate: enabled=$autoRotateEnabled, hold=$manualPortraitHoldActive, mode=$fullscreenMode, horizontal=${horizontalAdaptationEnabled.value}, requested=$targetToApply, fullscreen=$isFullscreenMode, portraitFs=$isPortraitFullscreen, verticalVideo=$isVerticalVideo, isCompactDevice=${windowSizeClass.isCompactDevice}, multiWindow=$isActivityInMultiWindowMode, pip=$isPipMode"
        )
    }
}

private fun enterVideoDetailInAppMini(
    miniPlayerManager: MiniPlayerManager?,
    miniPlayerMotion: VideoMiniPlayerMotion?,
    miniMotionAllowedState: State<Boolean>,
    player: ExoPlayer,
    currentBvid: String,
    uiState: VideoPlaybackUiState,
    presentationState: VideoDetailPresentationState,
    onHomeClick: () -> Unit,
    onBack: () -> Unit,
) {
    val miniMotionAllowed by miniMotionAllowedState
    miniPlayerManager?.let { manager ->
        // 用户显式点击「小窗」是明确的小窗意图，理应优先于「退出时停止播放」：
        // 那个设置约束的是普通返回/离开页面，不该把小窗请求改写成退出——
        // 否则按钮点了等于没点，还会顺手停掉播放（issue #1041 的现象）。

        //  [埋点] PiP 进入事件
        com.android.purebilibili.core.util.AnalyticsHelper.logPictureInPicture(
            videoId = currentBvid,
            action = "enter_mini"
        )

        // 1. 将当前播放器信息传递给小窗管理器
        val info = uiState as? VideoPlaybackUiState.Success
        manager.setVideoInfo(
            bvid = currentBvid,
            title = info?.info?.let {
                com.android.purebilibili.feature.video.state.resolvePlaybackNotificationTitle(it)
            } ?: "",
            cover = info?.info?.pic ?: "",
            owner = info?.info?.owner?.name ?: "",
            cid = info?.info?.cid ?: 0L,
            aid = info?.info?.aid ?: 0L,
            externalPlayer = player
        )

        // 主动点击仍优先使用小窗，现有设置只决定普通返回时的去向。
        val openMiniPlayer: () -> Unit = {
            manager.enterMiniMode(forced = true)
            presentationState.markNavigatingToMiniMode()
            onHomeClick()
        }
        val movingToMini = miniMotionAllowed && miniPlayerMotion?.tryStart(
            player = player,
            canCommit = { miniMotionAllowed && manager.player === player },
            onCommit = { openMiniPlayer() },
        ) == true
        if (!movingToMini) openMiniPlayer()
    } ?: run {
        // 如果 miniPlayerManager 不存在，直接返回
        com.android.purebilibili.core.util.Logger.w("VideoDetailScreen", "⚠️ miniPlayerManager 为 null，无法进入小窗")
        onBack()
    }
}

private fun enterVideoDetailSystemPip(
    activity: Activity?,
    context: Context,
    miniPlayerManager: MiniPlayerManager?,
    player: Player,
    currentBvid: String,
    videoPlayerBounds: State<android.graphics.Rect?>,
    showPipPermissionDialog: MutableState<Boolean>,
) {
    fun reportSystemPipEntryFailure() {
        if (isPictureInPicturePermissionGranted(context)) {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.w10v_pip_temp_unavail))
        } else {
            showPipPermissionDialog.value = true
        }
    }

    val hostActivity = activity ?: return
    if (hostActivity.isInPictureInPictureMode) return
    if (!hostActivity.packageManager.hasSystemFeature(
            android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE
        )
    ) {
        AppStatusPillBus.showOrToast(context, context.getString(R.string.w10v_pip_unsupported))
        return
    }

    val mini = miniPlayerManager ?: MiniPlayerManager.getInstance(context)
    try {
        val params = android.app.PictureInPictureParams.Builder()
            .setAspectRatio(
                resolveSafeAndroidPipRational(
                    videoWidth = player.videoSize.width,
                    videoHeight = player.videoSize.height,
                )
            )
            .setActions(buildPipPlaybackRemoteActions(context, player))
            .apply {
                videoPlayerBounds.value?.takeUnless { it.isEmpty }?.let(::setSourceRectHint)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setAutoEnterEnabled(player.isPlaying && mini.shouldEnterPip())
                    setSeamlessResizeEnabled(true)
                }
            }
            .build()

        com.android.purebilibili.core.util.AnalyticsHelper.logPictureInPicture(
            videoId = currentBvid,
            action = "enter_system_pip",
        )
        mini.updatePlaybackRoutePipRequest(true)
        if (!hostActivity.enterPictureInPictureMode(params)) {
            mini.updatePlaybackRoutePipRequest(false)
            reportSystemPipEntryFailure()
        }
    } catch (_: IllegalStateException) {
        mini.updatePlaybackRoutePipRequest(false)
        reportSystemPipEntryFailure()
    } catch (_: IllegalArgumentException) {
        mini.updatePlaybackRoutePipRequest(false)
        AppStatusPillBus.showOrToast(context, context.getString(R.string.w10v_pip_params_unsupported))
    } catch (_: SecurityException) {
        mini.updatePlaybackRoutePipRequest(false)
        reportSystemPipEntryFailure()
    }
}

private fun changeVideoDetailFullscreen(
    event: ContinuousPlayerTransitionEvent,
    activity: Activity?,
    player: Player,
    isFullscreenMode: Boolean,
    isPortraitFullscreenState: State<Boolean>,
    isPipModeState: State<Boolean>,
    isLandscape: Boolean,
    isVerticalVideo: Boolean,
    isOrientationDrivenFullscreen: Boolean,
    orientationPolicyDevice: Boolean,
    fullscreenMode: FullscreenMode,
    horizontalAdaptationEnabled: Boolean,
    systemAutoRotateEnabled: Boolean,
    appOrientationPolicy: AppOrientationPolicy,
    displayContext: AppDisplayContext,
    fullscreenRequestState: MutableState<VideoDetailFullscreenRequest>,
    manualPortraitHoldActiveState: MutableState<Boolean>,
    preserveCurrentFrameOnFullscreenChangeState: MutableState<Boolean>,
    pendingFullscreenPositionRestoreMs: MutableLongState,
    continuousFullscreenTransitionEnabled: Boolean,
    continuousPlayerPhaseState: State<ContinuousPlayerTransitionPhase>,
    applyContinuousPlayerDecision: (ContinuousPlayerTransitionDecision) -> Unit,
    latestOnImmersivePlaybackChangedState: State<(Boolean) -> Unit>,
    onOrientationApplied: ((Int) -> Unit)? = null,
) {
    val isPortraitFullscreen by isPortraitFullscreenState
    val isPipMode by isPipModeState
    var fullscreenRequest by fullscreenRequestState
    var manualPortraitHoldActive by manualPortraitHoldActiveState
    var preserveCurrentFrameOnFullscreenChange by preserveCurrentFrameOnFullscreenChangeState
    val continuousPlayerPhase by continuousPlayerPhaseState
    val latestOnImmersivePlaybackChanged by latestOnImmersivePlaybackChangedState
    com.android.purebilibili.core.util.Logger.d("VideoInputTrace") {
        "fullscreen_toggle fullscreen=$isFullscreenMode portraitFs=$isPortraitFullscreen " +
            "landscape=$isLandscape phase=$continuousPlayerPhase requested=${activity?.requestedOrientation}"
    }
    val currentPositionMs = player.currentPosition.coerceAtLeast(0L)
    val shouldPreserveCurrentFrame = activity != null &&
        shouldPreserveFullscreenPlaybackPosition(
            playbackState = player.playbackState,
            playWhenReady = player.playWhenReady,
            positionMs = currentPositionMs
        )
    preserveCurrentFrameOnFullscreenChange = shouldPreserveCurrentFrame
    if (shouldPreserveCurrentFrame) {
        pendingFullscreenPositionRestoreMs.longValue = currentPositionMs
    } else {
        pendingFullscreenPositionRestoreMs.longValue = -1L
    }
    // 横屏转场等待窗口旋转。竖屏单视频沿用普通全屏请求，窗口方向无需变化。
    val enterSinglePortrait = event == ContinuousPlayerTransitionEvent.Toggle && !isFullscreenMode &&
        resolvePhoneFullscreenEnterOrientation(fullscreenMode, isVerticalVideo) == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    if (continuousFullscreenTransitionEnabled && !enterSinglePortrait) {
        applyContinuousPlayerDecision(
            reduceContinuousPlayerTransition(
                phase = continuousPlayerPhase,
                event = event,
            )
        )
    } else toggleVideoDetailFullscreen(
        activity = activity,
        isOrientationDrivenFullscreen = isOrientationDrivenFullscreen,
        isFullscreenMode = isFullscreenMode,
        isCompactDevice = orientationPolicyDevice,
        fullscreenMode = fullscreenMode,
        isVerticalVideo = isVerticalVideo,
        preferPortraitForFlatFoldable = false,
        horizontalAdaptationEnabled = horizontalAdaptationEnabled,
        systemAutoRotateEnabled = systemAutoRotateEnabled,
        appOrientationPolicy = appOrientationPolicy,
        displayContext = displayContext,
        onFullscreenRequestChange = { request ->
            fullscreenRequest = request
            if (!isOrientationDrivenFullscreen || request == VideoDetailFullscreenRequest.SingleVideoPortrait) {
                latestOnImmersivePlaybackChanged(
                    request != VideoDetailFullscreenRequest.None || isPortraitFullscreen || isPipMode
                )
            }
        },
        onManualPortraitHoldActiveChange = { active -> manualPortraitHoldActive = active },
        onOrientationApplied = onOrientationApplied,
    )
}

@Composable
private fun VideoDetailRestoreInlineInputAfterFullscreen(
    currentBvid: String,
    isFullscreenMode: Boolean,
    isPortraitFullscreenState: State<Boolean>,
    introListState: LazyListState,
    commentListState: LazyListState,
    videoContentPagerState: PagerState,
    continuousPlayerPhaseState: State<ContinuousPlayerTransitionPhase>,
) {
    val isPortraitFullscreen by isPortraitFullscreenState
    val continuousPlayerPhase by continuousPlayerPhaseState
    // Fullscreen removes the inline scrollable nodes while retaining their states. A scroll
    // mutation from the old attachment must not suppress clicks/scrolls after reattachment.
    // stopScroll cancels the old mutation without changing the saved item/page position.
    var inlineContentWasFullscreen by remember(currentBvid) {
        mutableStateOf(isFullscreenMode || isPortraitFullscreen)
    }
    LaunchedEffect(currentBvid, isFullscreenMode, isPortraitFullscreen) {
        val fullscreenNow = isFullscreenMode || isPortraitFullscreen
        val returningToInline = inlineContentWasFullscreen && !fullscreenNow
        inlineContentWasFullscreen = fullscreenNow
        com.android.purebilibili.core.util.Logger.d("VideoInputTrace") {
            "presentation_changed fullscreen=$fullscreenNow returning=$returningToInline " +
                "introScrolling=${introListState.isScrollInProgress} commentScrolling=${commentListState.isScrollInProgress} " +
                "pagerScrolling=${videoContentPagerState.isScrollInProgress} phase=$continuousPlayerPhase"
        }
        if (returningToInline) {
            stopVideoDetailInlineScrolls(
                introListState = introListState,
                commentListState = commentListState,
                pagerState = videoContentPagerState,
            )
            com.android.purebilibili.core.util.Logger.d(
                "VideoDetailScreen",
                "Inline input restored after fullscreen: introScrolling=${introListState.isScrollInProgress} " +
                    "commentScrolling=${commentListState.isScrollInProgress} pagerScrolling=${videoContentPagerState.isScrollInProgress}",
            )
        }
    }
}

@Composable
private fun VideoDetailFullscreenPositionRestore(
    player: Player,
    currentBvid: String,
    playbackTargetCid: Long,
    isFullscreenMode: Boolean,
    pendingFullscreenPositionRestoreMs: MutableLongState,
) {
    // 原生与玻璃共用：结束或新的 seek 已取代切屏前的位置，不能再用旧进度覆盖重播。
    DisposableEffect(player, currentBvid, playbackTargetCid) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    pendingFullscreenPositionRestoreMs.longValue = -1L
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK ||
                    reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION
                ) {
                    pendingFullscreenPositionRestoreMs.longValue = -1L
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    LaunchedEffect(isFullscreenMode, player, currentBvid, playbackTargetCid) {
        val restorePositionMs = pendingFullscreenPositionRestoreMs.longValue
        if (restorePositionMs <= 0L) return@LaunchedEffect

        kotlinx.coroutines.withTimeoutOrNull(3_000L) {
            while (isActive) {
                if (
                    pendingFullscreenPositionRestoreMs.longValue != restorePositionMs ||
                    player.playbackState == Player.STATE_ENDED
                ) {
                    break
                }
                if (
                    player.mediaItemCount > 0 &&
                    player.playbackState == Player.STATE_READY
                ) {
                    val currentPositionMs = player.currentPosition.coerceAtLeast(0L)
                    if (currentPositionMs + 750L < restorePositionMs) {
                        player.seekTo(restorePositionMs)
                        com.android.purebilibili.core.util.Logger.d(
                            "VideoDetailScreen",
                            "Restored playback position after fullscreen change: " +
                                "${currentPositionMs}ms -> ${restorePositionMs}ms"
                        )
                    }
                    break
                }
                kotlinx.coroutines.delay(32L)
            }
        }
        pendingFullscreenPositionRestoreMs.longValue = -1L
    }
}

@Composable
private fun VideoDetailCommentInteractionEffects(
    bvid: String,
    openCommentRootRpidFromRoute: Long,
    openCommentTargetRpidFromRoute: Long,
    subReplyVisible: Boolean,
    subReplyLoading: Boolean,
    showCommentInputState: State<Boolean>,
    videoSharedPlaybackIntent: VideoSharedTransitionPlaybackIntent,
    isVideoPlaying: Boolean,
    viewModel: VideoPlaybackViewModel,
    player: Player,
) {
    val showCommentInput = showCommentInputState.value
    val routedCommentInteractionActive =
        (openCommentRootRpidFromRoute > 0L || openCommentTargetRpidFromRoute > 0L) &&
            (subReplyVisible || subReplyLoading)
    val commentInteractionActive =
        routedCommentInteractionActive || subReplyVisible || showCommentInput
    LaunchedEffect(commentInteractionActive) {
        viewModel.setCommentInteractionActive(commentInteractionActive)
    }
    DisposableEffect(viewModel) {
        onDispose {
            viewModel.setCommentInteractionActive(false)
        }
    }
    var hasAutoPausedForRoutedComment by rememberSaveable(
        bvid,
        openCommentRootRpidFromRoute,
        openCommentTargetRpidFromRoute
    ) {
        mutableStateOf(false)
    }
    LaunchedEffect(
        openCommentRootRpidFromRoute,
        openCommentTargetRpidFromRoute,
        videoSharedPlaybackIntent,
        isVideoPlaying,
        hasAutoPausedForRoutedComment
    ) {
        val shouldAutoPause =
            (openCommentRootRpidFromRoute > 0L || openCommentTargetRpidFromRoute > 0L) &&
                videoSharedPlaybackIntent == VideoSharedTransitionPlaybackIntent.ImmediatePlayback &&
                isVideoPlaying &&
                !hasAutoPausedForRoutedComment
        if (shouldAutoPause) {
            com.android.purebilibili.feature.video.usecase.pausePlayerFromUserAction(player)
            hasAutoPausedForRoutedComment = true
        }
    }
}

@Composable
private fun VideoDetailPlaybackMetadataEffect(
    uiState: VideoPlaybackUiState,
    isVisible: Boolean,
    playerState: VideoPlayerState,
    viewModel: VideoPlaybackViewModel,
    miniPlayerManager: MiniPlayerManager?,
    currentBvid: String,
    coverUrl: String,
    isPortraitFullscreen: Boolean,
    useSharedPortraitPlayer: Boolean,
    portraitSyncSnapshotBvid: String?,
    portraitSyncSnapshotCid: Long,
) {
    val latestIsPortraitFullscreen by rememberUpdatedState(isPortraitFullscreen)
    val latestPortraitSnapshotBvid by rememberUpdatedState(portraitSyncSnapshotBvid)
    val latestPortraitSnapshotCid by rememberUpdatedState(portraitSyncSnapshotCid)
    LaunchedEffect(uiState, isVisible, playerState.player) {
        if (uiState is VideoPlaybackUiState.Success) {
            if (!viewModel.isCurrentPlaybackSnapshot(uiState)) return@LaunchedEffect
            val info = uiState.info

            // 📱 [双重验证] 从当前分 P 或稿件 API dimension 字段设置预判断值
            resolveActiveVideoDimension(info, info.cid)?.let { dim ->
                playerState.setApiDimension(dim.width, dim.height, dim.rotate)
            }

            if (miniPlayerManager != null && isVisible &&
                com.android.purebilibili.feature.video.ui.pager
                    .shouldSyncInlineDetailMetadataToMiniPlayer(
                        isPortraitFullscreen = latestIsPortraitFullscreen,
                        useSharedPortraitPlayer = useSharedPortraitPlayer,
                        inlineBvid = currentBvid,
                        inlineCid = info.cid,
                        portraitSnapshotBvid = latestPortraitSnapshotBvid,
                        portraitSnapshotCid = latestPortraitSnapshotCid,
                    )
            ) {
                // Returning to a retained page must reclaim the session even when its BVID
                // has not changed. Cache deduplication must never gate player ownership.
                val shouldReclaimSession = shouldReclaimVideoPlaybackSession(
                    isVisible = isVisible,
                    isSessionActive = miniPlayerManager.isActive,
                    currentPlayer = miniPlayerManager.player,
                    currentBvid = miniPlayerManager.currentBvid,
                    currentCid = miniPlayerManager.currentCid,
                    pagePlayer = playerState.player,
                    pageBvid = currentBvid,
                    pageCid = info.cid,
                    isLeavingByNavigation = miniPlayerManager.isLeavingByNavigation,
                )
                if (shouldReclaimSession) {
                    miniPlayerManager.setVideoInfo(
                        bvid = currentBvid,
                        title = com.android.purebilibili.feature.video.state.resolvePlaybackNotificationTitle(info),
                        cover = info.pic,
                        owner = info.owner.name,
                        cid = info.cid,
                        aid = info.aid,
                        externalPlayer = playerState.player,
                        fromLeft = com.android.purebilibili.core.util.CardPositionManager.isCardOnLeft,
                    )
                }
                // This only assigns the state reference; no background serialization is needed.
                // Keep cache, metadata and player identity in the same main-thread handoff.
                miniPlayerManager.syncCurrentVideoInfo(
                    uiState,
                    expectedPlayer = playerState.player,
                    // 返回或重新接管会话时必须重发通知，不能仅凭相同文本跳过。
                    forceMetadataRefresh = shouldReclaimSession,
                )
            } else if (miniPlayerManager == null) {
                android.util.Log.w("VideoDetailScreen", "miniPlayerManager is null")
            }
        } else if (uiState is VideoPlaybackUiState.Loading) {
            playerState.updateMediaMetadata(
                title = "加载中...",
                artist = "",
                coverUrl = coverUrl
            )
        }
    }
}

@Composable
private fun VideoDetailPipPermissionDialog(showPipPermissionDialog: MutableState<Boolean>) {
    val context = LocalContext.current
    if (showPipPermissionDialog.value) {
        AppAlertDialog(
            onDismissRequest = { showPipPermissionDialog.value = false },
            title = {
                AppText(
                    context.getString(R.string.pb_pip_perm_title),
                    color = AppContentColors.primaryText(),
                )
            },
            text = {
                AppText(
                    context.getString(R.string.pb_pip_perm_message),
                    color = AppContentColors.secondaryText(),
                )
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        showPipPermissionDialog.value = false
                        openPictureInPictureSettings(context)
                    }
                ) {
                    AppText(context.getString(R.string.pb_pip_perm_go_settings))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showPipPermissionDialog.value = false }) {
                    AppText(
                        context.getString(R.string.pb_pip_perm_later),
                        color = AppContentColors.secondaryText(),
                    )
                }
            },
        )
    }
}

private fun createVideoDetailPlaybackActions(
    viewModel: VideoPlaybackViewModel,
    engagementViewModel: VideoEngagementViewModel,
    presentationState: VideoDetailPresentationState,
    context: Context,
): VideoDetailPlaybackActions = VideoDetailPlaybackActions(
    resolveNextWatch = viewModel::resolveNextWatchSuggestion,
    playNextWatch = viewModel::playNextWatchSuggestion,
    playbackEnds = viewModel.playbackEnds,
    changeQuality = viewModel::changeQuality,
    reloadVideo = viewModel::reloadVideo,
    retryPlayback = viewModel::retry,
    switchCdn = viewModel::switchCdn,
    switchCdnTo = viewModel::switchCdnTo,
    probeCdnCandidates = viewModel::probeCurrentCdnCandidates,
    setAudioMode = viewModel::setAudioMode,
    setSleepTimer = viewModel::setSleepTimer,
    switchPage = viewModel::switchPage,
    switchPageWithIntent = { index, kind -> viewModel.switchPageWithIntent(index, kind) },
    jumpToLastPlayedPart = viewModel::jumpToLastPlayedPart,
    dismissPartResumeNotice = viewModel::dismissPartResumeNotice,
    openDownloadDialog = viewModel::openDownloadDialog,
    showDanmakuSendDialog = viewModel::showDanmakuSendDialog,
    sendSameDanmaku = viewModel::sendSameDanmaku,
    skipSponsorSegment = viewModel::skipCurrentSponsorSegment,
    skipListedSponsorSegment = viewModel::skipSponsorSegment,
    dismissSponsorSkipButton = viewModel::dismissSponsorSkipButton,
    voteSponsorSegment = viewModel::voteCurrentSponsorSegment,
    undoSponsorSkip = viewModel::undoLastSponsorSkip,
    dismissSponsorUndoSkip = viewModel::dismissSponsorUndoSkip,
    voteSponsorUndoSkip = viewModel::voteSponsorUndoSkip,
    unmuteSponsorSegmentNow = viewModel::unmuteSponsorSegmentNow,
    openSponsorContributionEditor = viewModel::openSponsorContributionEditor,
    markWholeVideoAsSponsor = viewModel::markWholeVideoAsSponsor,
    editSponsorContribution = viewModel::editSponsorContribution,
    submitSponsorContribution = viewModel::submitSponsorContribution,
    cancelSponsorContribution = viewModel::cancelSponsorContribution,
    notifyExplicitSeek = viewModel::notifyPluginsOfExplicitSeek,
    setVideoCodec = viewModel::setVideoCodec,
    setVideoSecondCodec = viewModel::setVideoSecondCodec,
    setAudioQuality = viewModel::setAudioQuality,
    applyPlaybackSpeed = viewModel::applyPlaybackSpeedFromUi,
    changeAudioLanguage = viewModel::changeAudioLanguage,
    saveCover = { viewModel.saveCover(context) },
    downloadAudio = { viewModel.downloadAudio(context) },
    selectSubtitleTrack = viewModel::selectSubtitleTrack,
    showFavoriteFolderDialog = viewModel::showFavoriteFolderDialog,
    toggleFavoriteFolderSelection = viewModel::toggleFavoriteFolderSelection,
    saveFavoriteFolderSelection = viewModel::saveFavoriteFolderSelection,
    dismissFavoriteFolderDialog = viewModel::dismissFavoriteFolderDialog,
    createFavoriteFolder = viewModel::createFavoriteFolder,
    retryAiSummary = viewModel::retryAiSummary,
    createVideoNoteDraftFromAiSummary = viewModel::createVideoNoteDraftFromAiSummary,
    undoLastVideoNoteAppend = viewModel::undoLastVideoNoteAppend,
    captureVideoCompanionSnapshot = viewModel::captureVideoCompanionSnapshot,
    captureVideoCompanionFrame = viewModel::captureVideoCompanionFrame,
    hasActiveCompanionPlayer = viewModel::hasActiveCompanionPlayer,
    appendCompanionBlocksToVideoNoteDraft = { blocks, token ->
        viewModel.appendBlocksToCurrentVideoNoteDraft(
            appendedBlocks = blocks,
            bannerText = "\n\n",
            appendToken = token,
            markFromAiSummary = true,
            feedbackProvider = { hadExisting ->
                if (hadExisting) {
                    "已将伴读摘录追加到当前草稿末尾（尚未保存到 B 站）。"
                } else {
                    "已将伴读摘录写入本地草稿（尚未保存到 B 站）。"
                }
            },
        )
    },
    openVideoNoteWithPostcard = viewModel::openVideoNoteWithPostcard,
    openVideoNoteEditor = viewModel::openVideoNoteEditor,
    closeVideoNoteEditor = viewModel::closeVideoNoteEditor,
    updateVideoNoteEditorDocument = viewModel::updateVideoNoteEditorDocument,
    currentVideoNoteTimestamp = viewModel::currentVideoNoteTimestamp,
    seekTo = viewModel::seekTo,
    saveVideoNote = viewModel::saveVideoNote,
    deleteVideoNote = viewModel::deleteVideoNote,
    retryVideoNote = viewModel::retryVideoNote,
    loadMorePublicVideoNotes = viewModel::loadMorePublicVideoNotes,
    openRootCommentComposer = viewModel::openRootCommentComposer,
    replyTo = {
        viewModel.setReplyingTo(it)
        viewModel.showCommentInputDialog()
    },
    markVideoNotInterested = viewModel::markVideoNotInterested,
    likeDanmaku = { viewModel.likeDanmaku(it) },
    likeDanmakuToggle = { dmid, like -> viewModel.likeDanmaku(dmid, like) },
    likedDanmakuIds = viewModel.likedDanmakuIds,
    reportDanmaku = { dmid, reason -> viewModel.reportDanmaku(dmid, reason) },
    recallDanmaku = { viewModel.recallDanmaku(it) },
    menuActions = com.android.purebilibili.feature.video.ui.overlay.PiliPlayerMenuActions(
        onWatchLater = engagementViewModel::toggleWatchLater,
        onReplacePlaybackSources = { expectedBvid, expectedCid, videoUrl, audioUrl ->
            if (!viewModel.replacePlaybackSourcesForMenu(expectedBvid, expectedCid, videoUrl, audioUrl)) {
                AppStatusPillBus.showOrToast(context, "播放地址未应用，当前视频可能已切换")
            }
        },
    ),
)

private fun createVideoDetailCommentActions(
    commentViewModel: VideoCommentViewModel,
    likeComment: (Long) -> Unit,
): VideoDetailCommentActions = VideoDetailCommentActions(
    loadComments = commentViewModel::loadComments,
    refreshComments = commentViewModel::refreshComments,
    setSortMode = commentViewModel::setSortMode,
    deleteComment = commentViewModel::deleteComment,
    startDissolve = commentViewModel::startDissolve,
    loadMoreSubReplies = commentViewModel::loadMoreSubReplies,
    refreshSubReplies = commentViewModel::refreshSubReplies,
    setSubReplySortMode = commentViewModel::setSubReplySortMode,
    openSubReply = commentViewModel::openSubReply,
    openSubReplyConversation = commentViewModel::openSubReplyConversation,
    closeSubReplyConversation = commentViewModel::closeSubReplyConversation,
    closeSubReply = commentViewModel::closeSubReply,
    startSubDissolve = commentViewModel::startSubDissolve,
    deleteSubComment = commentViewModel::deleteSubComment,
    likeComment = likeComment,
    hateComment = commentViewModel::hateComment,
    reportComment = { rpid, reason -> commentViewModel.reportComment(rpid, reason) },
    toggleTopComment = commentViewModel::toggleTopComment,
    checkCommentFraud = commentViewModel::checkCommentFraud
)

@Stable
private class VideoDetailEntryMotionState(
    val navigationOwnsContentEntrance: Boolean,
    val localEntryMotionEnabled: Boolean,
    val navigationOwnsEntryMotion: Boolean,
    val isTransitionFinished: Boolean,
    val entryVisualProgress: Animatable<Float, AnimationVector1D>,
    val detailInfoRevealProgress: Animatable<Float, AnimationVector1D>,
)

@Composable
private fun rememberVideoDetailEntryMotionState(
    transitionEnabled: Boolean,
    deferVideoDetailEntryContent: Boolean,
    entryNavigationTransitionScope: Any?,
    entryTransitionFinished: Boolean,
    entryPhaseDurationMillis: Int,
    entryHeroDriver: Any?,
): VideoDetailEntryMotionState {
    val navigationOwnsContentEntrance =
        com.android.purebilibili.core.ui.animation.LocalNavigationOwnsContentEntrance.current
    val localEntryMotionEnabled = transitionEnabled && !navigationOwnsContentEntrance
    val entryVisualEnabled = localEntryMotionEnabled && !deferVideoDetailEntryContent
    val navigationOwnsEntryMotion = !localEntryMotionEnabled && entryNavigationTransitionScope != null
    var legacyEntryVisualFinished by remember {
        mutableStateOf(
            when {
                deferVideoDetailEntryContent -> false
                !localEntryMotionEnabled -> true
                else -> false
            }
        )
    }
    val isTransitionFinished = if (navigationOwnsEntryMotion) {
        entryTransitionFinished
    } else {
        legacyEntryVisualFinished
    }
    val entryVisualProgress = remember(entryVisualEnabled) {
        Animatable(if (entryVisualEnabled) 0f else 1f)
    }
    val detailInfoRevealProgress = remember(localEntryMotionEnabled) {
        Animatable(if (localEntryMotionEnabled) 0f else 1f)
    }
    LaunchedEffect(localEntryMotionEnabled, entryPhaseDurationMillis, entryHeroDriver) {
        if (!localEntryMotionEnabled || entryHeroDriver != null) {
            detailInfoRevealProgress.snapTo(1f)
        } else {
            detailInfoRevealProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = entryPhaseDurationMillis.coerceAtLeast(1),
                    delayMillis = 48,
                    easing = AppMotionEasing.M1Standard,
                ),
            )
        }
    }
    LaunchedEffect(
        deferVideoDetailEntryContent,
        entryTransitionFinished,
        entryVisualEnabled,
        entryPhaseDurationMillis,
        entryHeroDriver,
        localEntryMotionEnabled,
        navigationOwnsEntryMotion,
    ) {
        if (navigationOwnsEntryMotion) return@LaunchedEffect
        when {
            entryHeroDriver != null -> {
                if (entryTransitionFinished) {
                    entryVisualProgress.snapTo(1f)
                    legacyEntryVisualFinished = true
                }
            }
            deferVideoDetailEntryContent -> {
                if (entryTransitionFinished) {
                    entryVisualProgress.snapTo(1f)
                    legacyEntryVisualFinished = true
                } else if (!isTransitionFinished) {
                    entryVisualProgress.snapTo(0f)
                }
            }
            !localEntryMotionEnabled -> {
                entryVisualProgress.snapTo(1f)
                legacyEntryVisualFinished = true
            }
            else -> {
                if (isTransitionFinished) {
                    entryVisualProgress.snapTo(1f)
                    return@LaunchedEffect
                }
                entryVisualProgress.snapTo(0f)
                entryVisualProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = entryPhaseDurationMillis,
                        easing = AppMotionEasing.M1Standard,
                    ),
                )
                legacyEntryVisualFinished = true
            }
        }
    }
    return VideoDetailEntryMotionState(
        navigationOwnsContentEntrance = navigationOwnsContentEntrance,
        localEntryMotionEnabled = localEntryMotionEnabled,
        navigationOwnsEntryMotion = navigationOwnsEntryMotion,
        isTransitionFinished = isTransitionFinished,
        entryVisualProgress = entryVisualProgress,
        detailInfoRevealProgress = detailInfoRevealProgress,
    )
}

@Stable
private class VideoDetailSettingsAndOverlayState(
    val commentMemberDecorationsEnabledHandle: State<Boolean>,
    val homeSettingsHandle: State<com.android.purebilibili.core.store.HomeSettings>,
    val headerSettingsHandle: State<SettingsManager.VideoDetailHeaderSettings?>,
    val preferredCommentSortModeHandle: State<CommentSortMode>,
    val sortPreferenceScope: kotlinx.coroutines.CoroutineScope,
    val showFavoriteFolderDialogHandle: State<Boolean>,
    val showCommentInputHandle: State<Boolean>,
    val hazeState: dev.chrisbanes.haze.HazeState,
    val sponsorSegmentHandle: State<com.android.purebilibili.data.model.response.SponsorSegment?>,
    val showSponsorSkipButtonHandle: State<Boolean>,
    val sponsorUndoSkipStateHandle: State<com.android.purebilibili.feature.video.viewmodel.SponsorUndoSkipUiState?>,
    val sponsorMuteBannerStateHandle: State<com.android.purebilibili.feature.video.viewmodel.SponsorMuteBannerUiState?>,
    val sponsorContributionStateHandle: State<com.android.purebilibili.feature.video.viewmodel.SponsorContributionUiState>,
)

@Composable
private fun rememberVideoDetailSettingsAndOverlayState(
    context: android.content.Context,
    lifecycle: androidx.lifecycle.Lifecycle,
    viewModel: VideoPlaybackViewModel,
    commentViewModel: VideoCommentViewModel,
    aid: Long?,
): VideoDetailSettingsAndOverlayState {
    val commentDefaultSortModeHandle = remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getCommentDefaultSortMode(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) { com.android.purebilibili.core.store.SettingsManager.getCommentDefaultSortModeSync(context) },
        lifecycle = lifecycle,
    )
    val commentMemberDecorationsEnabledHandle = remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getCommentMemberDecorationsEnabled(context)
    }.collectAsStateWithLifecycle(
        initialValue = false,
        lifecycle = lifecycle,
    )
    val homeSettingsHandle = remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getHomeSettings(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember {
            com.android.purebilibili.core.store.SettingsManager.getInitialHomeSettings()
        },
        lifecycle = lifecycle,
    )
    // 缓存详情可能先于设置到达。手机和分栏共用同一份首帧布局设置。
    val headerSettingsHandle = remember(context) {
        VideoDetailSettingsCache.get(context).header
    }.collectAsStateWithLifecycle(lifecycle = lifecycle)
    val preferredCommentSortModeHandle = remember(commentDefaultSortModeHandle) {
        derivedStateOf { CommentSortMode.fromApiMode(commentDefaultSortModeHandle.value) }
    }
    VideoDetailCommentFraudOverlayAdapter(
        playbackViewModel = viewModel,
        commentViewModel = commentViewModel,
        aid = aid,
    )
    val sortPreferenceScope = rememberCoroutineScope()
    val showFavoriteFolderDialogHandle = viewModel.favoriteFolderDialogVisible.collectAsStateWithLifecycle()
    val showCommentInputHandle = viewModel.showCommentDialog.collectAsStateWithLifecycle()
    val hazeState = rememberRecoverableHazeState()
    val sponsorSegmentHandle = viewModel.currentSponsorSegment.collectAsStateWithLifecycle()
    val showSponsorSkipButtonHandle = viewModel.showSkipButton.collectAsStateWithLifecycle()
    val sponsorUndoSkipStateHandle = viewModel.sponsorUndoSkipUiState.collectAsStateWithLifecycle()
    val sponsorMuteBannerStateHandle = viewModel.sponsorMuteBannerUiState.collectAsStateWithLifecycle()
    val sponsorContributionStateHandle = viewModel.sponsorContributionUiState.collectAsStateWithLifecycle()
    return remember(
        commentMemberDecorationsEnabledHandle,
        homeSettingsHandle,
        headerSettingsHandle,
        preferredCommentSortModeHandle,
        sortPreferenceScope,
        showFavoriteFolderDialogHandle,
        showCommentInputHandle,
        hazeState,
        sponsorSegmentHandle,
        showSponsorSkipButtonHandle,
        sponsorUndoSkipStateHandle,
        sponsorMuteBannerStateHandle,
        sponsorContributionStateHandle,
    ) {
        VideoDetailSettingsAndOverlayState(
            commentMemberDecorationsEnabledHandle = commentMemberDecorationsEnabledHandle,
            homeSettingsHandle = homeSettingsHandle,
            headerSettingsHandle = headerSettingsHandle,
            preferredCommentSortModeHandle = preferredCommentSortModeHandle,
            sortPreferenceScope = sortPreferenceScope,
            showFavoriteFolderDialogHandle = showFavoriteFolderDialogHandle,
            showCommentInputHandle = showCommentInputHandle,
            hazeState = hazeState,
            sponsorSegmentHandle = sponsorSegmentHandle,
            showSponsorSkipButtonHandle = showSponsorSkipButtonHandle,
            sponsorUndoSkipStateHandle = sponsorUndoSkipStateHandle,
            sponsorMuteBannerStateHandle = sponsorMuteBannerStateHandle,
            sponsorContributionStateHandle = sponsorContributionStateHandle,
        )
    }
}

@Composable
private fun VideoDetailExternalQueueVisibilityEffect(
    playerHandlesAndQueue: VideoDetailPlayerHandlesAndQueueState,
    showExternalPlaylistQueueSheetState: MutableState<Boolean>,
) {
    val shouldShowExternalPlaylistQueueBar = playerHandlesAndQueue.shouldShowExternalPlaylistQueueBar
    LaunchedEffect(shouldShowExternalPlaylistQueueBar) {
        if (!shouldShowExternalPlaylistQueueBar) {
            showExternalPlaylistQueueSheetState.value = false
        }
    }
}

@Composable
private fun VideoDetailPhoneAutoRotateEffectsHost(
    context: android.content.Context,
    activity: android.app.Activity?,
    appOrientationPolicy: AppOrientationPolicy,
    sensorAutoRotateEnabled: Boolean,
    systemAutoRotateEnabled: Boolean,
    isFullscreenMode: Boolean,
    fullscreenMode: com.android.purebilibili.core.store.FullscreenMode,
    useTabletLayout: Boolean,
    orientationPolicyDevice: Boolean,
    isOrientationDrivenFullscreen: Boolean,
    manualPortraitHoldActive: Boolean,
    onReleaseManualPortraitHold: () -> Unit,
    isActivityInMultiWindowMode: Boolean,
    isPipMode: Boolean,
    isPortraitFullscreen: Boolean,
    displayContext: com.android.purebilibili.core.util.AppDisplayContext,
    isFullscreenPlayerLocked: Boolean,
    orientationRequestsAllowed: Boolean,
    latestOrientationRequestsAllowed: State<Boolean>,
    userRequestedFullscreen: Boolean,
    onClearUserRequestedFullscreen: () -> Unit,
    landscapeHoldEnabledState: State<Boolean>,
    rotationSensitivityState: State<com.android.purebilibili.core.util.PlayerRotationSensitivity>,
    lastLandscapeAppliedAtMsState: MutableState<Long?>,
    lastPortraitAppliedAtMsState: MutableState<Long?>,
) {
    VideoDetailPhoneAutoRotateEffects(
        context = context,
        activity = activity,
        appOrientationPolicy = appOrientationPolicy,
        sensorAutoRotateEnabled = sensorAutoRotateEnabled,
        systemAutoRotateEnabled = systemAutoRotateEnabled,
        isFullscreenMode = isFullscreenMode,
        fullscreenMode = fullscreenMode,
        useTabletLayout = useTabletLayout,
        orientationPolicyDevice = orientationPolicyDevice,
        isOrientationDrivenFullscreen = isOrientationDrivenFullscreen,
        manualPortraitHoldActive = manualPortraitHoldActive,
        onReleaseManualPortraitHold = onReleaseManualPortraitHold,
        isActivityInMultiWindowMode = isActivityInMultiWindowMode,
        isPipMode = isPipMode,
        isPortraitFullscreen = isPortraitFullscreen,
        displayContext = displayContext,
        isFullscreenPlayerLocked = isFullscreenPlayerLocked,
        orientationRequestsAllowed = orientationRequestsAllowed,
        latestOrientationRequestsAllowed = latestOrientationRequestsAllowed,
        userRequestedFullscreen = userRequestedFullscreen,
        onClearUserRequestedFullscreen = onClearUserRequestedFullscreen,
        landscapeHoldEnabled = landscapeHoldEnabledState.value,
        rotationSensitivity = rotationSensitivityState.value,
        lastLandscapeAppliedAtMsState = lastLandscapeAppliedAtMsState,
        lastPortraitAppliedAtMsState = lastPortraitAppliedAtMsState,
    )
}

@Stable
private class VideoDetailPlayerHandlesAndQueueState(
    val sleepTimerMinutesHandle: State<Int?>,
    val viewPointsHandle: State<List<com.android.purebilibili.data.model.response.ViewPoint>>,
    val pbpProgressDataHandle: State<com.android.purebilibili.feature.video.progress.PbpProgressData?>,
    val progressPeakDanmakuEnabledHandle: State<Boolean>,
    val sponsorProgressMarkersHandle: State<List<com.android.purebilibili.data.model.response.SponsorProgressMarker>>,
    val sponsorSegmentInfoHandle: State<List<com.android.purebilibili.data.model.response.SponsorProgressMarker>>,
    val codecPreferenceHandle: State<String>,
    val secondCodecPreferenceHandle: State<String>,
    val audioQualityPreferenceHandle: State<Int>,
    val videoPlayerBounds: MutableState<android.graphics.Rect?>,
    val videoPlayerRootBottomPx: MutableIntState,
    val showPipPermissionDialog: MutableState<Boolean>,
    val returnMediaGeometry: VideoDetailReturnMediaGeometry,
    val playlistUiStateHandle: State<PlaylistUiState>,
) {
    val currentPlayMode: com.android.purebilibili.feature.video.player.PlayMode
        get() = playlistUiStateHandle.value.playMode
    val playlistItems: List<com.android.purebilibili.feature.video.player.PlaylistItem>
        get() = playlistUiStateHandle.value.playlist
    val playlistCurrentIndex: Int
        get() = playlistUiStateHandle.value.currentIndex
    val isExternalPlaylist: Boolean
        get() = playlistUiStateHandle.value.isExternalPlaylist
    val externalPlaylistSource: com.android.purebilibili.feature.video.player.ExternalPlaylistSource
        get() = playlistUiStateHandle.value.externalPlaylistSource
    val shouldShowExternalPlaylistQueueBar: Boolean
        get() {
            val state = playlistUiStateHandle.value
            return shouldShowExternalPlaylistQueueBarByPolicy(
                isExternalPlaylist = state.isExternalPlaylist,
                externalPlaylistSource = state.externalPlaylistSource,
                playlistSize = state.playlist.size,
            )
        }
    val externalPlaylistQueueTitle: String
        get() = resolveExternalPlaylistQueueTitle(playlistUiStateHandle.value.externalPlaylistSource)
}

@Composable
private fun rememberVideoDetailPlayerHandlesAndQueueState(
    context: android.content.Context,
    lifecycle: androidx.lifecycle.Lifecycle,
    viewModel: VideoPlaybackViewModel,
    currentBvid: String,
): VideoDetailPlayerHandlesAndQueueState {
    val sleepTimerMinutesHandle = viewModel.sleepTimerMinutes.collectAsStateWithLifecycle()
    val viewPointsHandle = viewModel.viewPoints.collectAsStateWithLifecycle()
    val pbpProgressDataHandle = viewModel.pbpProgressData.collectAsStateWithLifecycle()
    val progressPeakDanmakuEnabledHandle = remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getProgressPeakDanmakuEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val sponsorProgressMarkersHandle = viewModel.sponsorProgressMarkers.collectAsStateWithLifecycle()
    val sponsorSegmentInfoHandle = viewModel.sponsorSegmentInfo.collectAsStateWithLifecycle()
    val codecPreferenceHandle = viewModel.videoCodecPreference.collectAsStateWithLifecycle()
    val secondCodecPreferenceHandle = viewModel.videoSecondCodecPreference.collectAsStateWithLifecycle()
    val audioQualityPreferenceHandle = viewModel.audioQualityPreference.collectAsStateWithLifecycle()
    val videoPlayerBounds = remember { mutableStateOf<android.graphics.Rect?>(null) }
    val videoPlayerRootBottomPx = remember { mutableIntStateOf(0) }
    val showPipPermissionDialog = rememberSaveable { mutableStateOf(false) }
    val returnMediaGeometry = remember(currentBvid) { VideoDetailReturnMediaGeometry() }
    val playlistUiStateHandle = PlaylistManager.uiState.collectAsStateWithLifecycle(
        initialValue = PlaylistUiState(),
        lifecycle = lifecycle,
    )
    return remember(
        sleepTimerMinutesHandle,
        viewPointsHandle,
        pbpProgressDataHandle,
        progressPeakDanmakuEnabledHandle,
        sponsorProgressMarkersHandle,
        sponsorSegmentInfoHandle,
        codecPreferenceHandle,
        secondCodecPreferenceHandle,
        audioQualityPreferenceHandle,
        videoPlayerBounds,
        videoPlayerRootBottomPx,
        showPipPermissionDialog,
        returnMediaGeometry,
        playlistUiStateHandle,
    ) {
        VideoDetailPlayerHandlesAndQueueState(
            sleepTimerMinutesHandle = sleepTimerMinutesHandle,
            viewPointsHandle = viewPointsHandle,
            pbpProgressDataHandle = pbpProgressDataHandle,
            progressPeakDanmakuEnabledHandle = progressPeakDanmakuEnabledHandle,
            sponsorProgressMarkersHandle = sponsorProgressMarkersHandle,
            sponsorSegmentInfoHandle = sponsorSegmentInfoHandle,
            codecPreferenceHandle = codecPreferenceHandle,
            secondCodecPreferenceHandle = secondCodecPreferenceHandle,
            audioQualityPreferenceHandle = audioQualityPreferenceHandle,
            videoPlayerBounds = videoPlayerBounds,
            videoPlayerRootBottomPx = videoPlayerRootBottomPx,
            showPipPermissionDialog = showPipPermissionDialog,
            returnMediaGeometry = returnMediaGeometry,
            playlistUiStateHandle = playlistUiStateHandle,
        )
    }
}

private class DetailPlaybackFlags(player: Player) {
    var playing by mutableStateOf(player.isPlaying)
        private set
    var pausedForCollapse by mutableStateOf(resolveIsPlaybackPausedForCollapse(player.playWhenReady, player.playbackState))
        private set

    fun sync(player: Player) {
        playing = player.isPlaying
        pausedForCollapse = resolveIsPlaybackPausedForCollapse(player.playWhenReady, player.playbackState)
    }
}

@Composable
private fun rememberDetailPlaybackFlags(player: Player): DetailPlaybackFlags {
    val flags = remember(player) { DetailPlaybackFlags(player) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                if (events.contains(Player.EVENT_IS_PLAYING_CHANGED) ||
                    events.contains(Player.EVENT_PLAY_WHEN_READY_CHANGED) ||
                    events.contains(Player.EVENT_PLAYBACK_STATE_CHANGED)
                ) flags.sync(player)
            }
        }
        player.addListener(listener)
        flags.sync(player)
        onDispose { player.removeListener(listener) }
    }
    return flags
}

@Composable
private fun rememberDetailSurfaceTransition(bvid: String, transitionEnabled: Boolean): Pair<Boolean, Boolean> {
    val context = LocalContext.current
    val liveSurfaceTransitionPreference by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getLiveSurfaceCardTransitionEnabled(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember {
            com.android.purebilibili.core.store.SettingsManager.getInitialLiveSurfaceCardTransitionEnabled()
        },
    )
    val sharedContainerActive =
        com.android.purebilibili.navigation3.LocalNavigationSharedContainerSources.current != null
    val liveSurfaceCardTransitionEnabled = resolveNavigationLiveSurfaceTextureEnabled(
        cardTransitionEnabled = transitionEnabled,
        sharedContainerActive = sharedContainerActive,
        liveSurfaceCardTransitionEnabled = liveSurfaceTransitionPreference,
    )
    val videoTransitionAdaptiveInfo = LocalVideoTransitionAdaptiveInfo.current
    var hasEnteredFoldedPosture by remember(bvid) {
        mutableStateOf(!shouldUseVideoDetailSharedElementMorph(videoTransitionAdaptiveInfo.foldPosture))
    }
    SideEffect {
        if (!shouldUseVideoDetailSharedElementMorph(videoTransitionAdaptiveInfo.foldPosture) &&
            !hasEnteredFoldedPosture
        ) {
            hasEnteredFoldedPosture = true
        }
    }
    val allowLivePlayerSharedElement = remember(
        transitionEnabled,
        liveSurfaceCardTransitionEnabled,
        videoTransitionAdaptiveInfo.foldPosture,
        hasEnteredFoldedPosture,
    ) {
        shouldAttachVideoDetailSharedElementAfterPosture(
            foldPosture = videoTransitionAdaptiveInfo.foldPosture,
            hasEnteredFoldedPosture = hasEnteredFoldedPosture,
        ) && resolveAllowLivePlayerSharedElementForMorph(
            cardTransitionEnabled = transitionEnabled,
            liveSurfaceCardTransitionEnabled = liveSurfaceCardTransitionEnabled,
        )
    }
    return liveSurfaceCardTransitionEnabled to allowLivePlayerSharedElement
}

private class VideoDetailSystemBarsBackupState(
    val window: android.view.Window?,
    val entryRequestedOrientationState: androidx.compose.runtime.MutableIntState,
    val insetsController: androidx.core.view.WindowInsetsControllerCompat?,
    val originalSystemBarsSnapshotState: MutableState<VideoDetailSystemBarsSnapshot>,
    val hideGlobalStatusBar: Boolean,
    val restoreStatusBar: () -> Unit,
)

@Composable
private fun rememberVideoDetailSystemBarsBackupState(
    activity: Activity?,
): VideoDetailSystemBarsBackupState {
    val window = remember { activity?.window }
    val entryRequestedOrientationState = rememberSaveable {
        mutableIntStateOf(
            resolveVideoDetailEntryOrientationSnapshot(
                currentRequestedOrientation = activity?.requestedOrientation
            )
        )
    }
    val insetsController = remember {
        if (window != null && activity != null) {
            WindowCompat.getInsetsController(window, window.decorView)
        } else null
    }
    val originalSystemBarsSnapshotState = remember(window, insetsController) {
        mutableStateOf(
            resolveVideoDetailSystemBarsSnapshot(
                statusBarColor = window?.let(::getWindowStatusBarColor),
                navigationBarColor = window?.let(::getWindowNavigationBarColor),
                lightStatusBars = insetsController?.isAppearanceLightStatusBars,
                lightNavigationBars = insetsController?.isAppearanceLightNavigationBars,
                systemBarsBehavior = insetsController?.systemBarsBehavior,
                fallbackColor = android.graphics.Color.TRANSPARENT,
                fallbackLightBars = true,
                fallbackSystemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            )
        )
    }
    //  [修复] 系统栏可见期间持续刷新快照：此前只在首次组合捕获一次，若用户在
    //  沉浸播放期间切换深浅主题，退出时会恢复到陈旧的图标明暗/栏色。
    //  仅在系统栏可见时刷新，避免把沉浸期间被本页隐藏的状态当作"原始状态"。
    val hideGlobalStatusBar = com.android.purebilibili.core.ui.LocalHideGlobalStatusBar.current
    SideEffect {
        val controller = insetsController
        val hostWindow = window
        if (controller == null || hostWindow == null) return@SideEffect
        val visibilityType = if (hideGlobalStatusBar) {
            WindowInsetsCompat.Type.navigationBars()
        } else {
            WindowInsetsCompat.Type.systemBars()
        }
        val systemBarsVisible = ViewCompat.getRootWindowInsets(hostWindow.decorView)
            ?.isVisible(visibilityType) ?: true
        if (!systemBarsVisible) return@SideEffect
        originalSystemBarsSnapshotState.value = resolveVideoDetailSystemBarsSnapshot(
            statusBarColor = getWindowStatusBarColor(hostWindow),
            navigationBarColor = getWindowNavigationBarColor(hostWindow),
            lightStatusBars = controller.isAppearanceLightStatusBars,
            lightNavigationBars = controller.isAppearanceLightNavigationBars,
            systemBarsBehavior = controller.systemBarsBehavior,
            fallbackColor = android.graphics.Color.TRANSPARENT,
            fallbackLightBars = true,
            fallbackSystemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
        )
    }
    val restoreStatusBar = remember(hideGlobalStatusBar) {
        {
            if (window != null && insetsController != null) {
                if (shouldShowSystemBarsOnVideoDetailExit()) {
                    com.android.purebilibili.core.ui.showSystemBarsRespectingGlobalPolicy(
                        insetsController = insetsController,
                        hideGlobalStatusBar = hideGlobalStatusBar,
                    )
                }
                val snapshot = originalSystemBarsSnapshotState.value
                if (!hideGlobalStatusBar) {
                    insetsController.systemBarsBehavior = snapshot.systemBarsBehavior
                }
                insetsController.isAppearanceLightStatusBars = snapshot.lightStatusBars
                insetsController.isAppearanceLightNavigationBars = snapshot.lightNavigationBars
                setWindowStatusBarColor(window, snapshot.statusBarColor)
                setWindowNavigationBarColor(window, snapshot.navigationBarColor)
            }
        }
    }
    return VideoDetailSystemBarsBackupState(
        window = window,
        entryRequestedOrientationState = entryRequestedOrientationState,
        insetsController = insetsController,
        originalSystemBarsSnapshotState = originalSystemBarsSnapshotState,
        hideGlobalStatusBar = hideGlobalStatusBar,
        restoreStatusBar = restoreStatusBar,
    )
}

private class VideoDetailResidentCoverState(
    val miuixVisualAssetsActive: Boolean,
    val residentCoverSource: VideoDetailResidentCoverSource?,
    val hasResidentReturnCover: Boolean,
    val hasDecodedResidentReturnCoverState: MutableState<Boolean>,
    val detailContentReadyForLiveReturnMorph: Boolean,
)

@Composable
private fun rememberVideoDetailResidentCoverState(
    bvid: String,
    sourceRouteForSharedElement: String?,
    coverUrl: String,
    uiState: VideoPlaybackUiState,
    entryOwnsMiuixCardTransition: Boolean,
    isCommittedCardReturn: Boolean,
    videoCardDepthBackgroundState: com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundState,
): VideoDetailResidentCoverState {
    val miuixVisualAssetsActive = shouldConsumeMiuixTransitionVisualAssets(
        entryOwnsMiuixCardTransition = entryOwnsMiuixCardTransition,
        phase = videoCardDepthBackgroundState.phaseProvider(),
        isReturnGestureInProgress = isCommittedCardReturn &&
            videoCardDepthBackgroundState.isReturnGestureInProgressProvider(),
        isGestureRestoreInProgress = isCommittedCardReturn &&
            videoCardDepthBackgroundState.isGestureRestoreInProgressProvider(),
    )
    val miuixCoverSnapshot =
        com.android.purebilibili.core.ui.transition.LocalMiuixVideoCardTransitionState.current
            .sourceChromeSnapshot
            .takeIf { miuixVisualAssetsActive }
    val entryClickCoverSnapshot = remember(bvid, sourceRouteForSharedElement) {
        val expectedSourceKey = com.android.purebilibili.core.ui.transition
            .normalizeSharedElementSourceRoute(sourceRouteForSharedElement)
            ?.let { "$it:${bvid.trim()}" }
        com.android.purebilibili.core.util.CardPositionManager.lastClickedVideoSourceChromeSnapshot
            ?.takeIf {
                expectedSourceKey != null &&
                    com.android.purebilibili.core.util.CardPositionManager.lastClickedVideoSourceKey == expectedSourceKey
            }
    }
    val clickCoverSnapshot =
        com.android.purebilibili.core.util.CardPositionManager.lastClickedVideoSourceChromeSnapshot
            // 相邻点击即使被导航防抖拒绝，也不能替换当前详情的封面来源。
            .takeIf { miuixVisualAssetsActive && it === miuixCoverSnapshot }
            ?: entryClickCoverSnapshot
    val homePrefetchCover = remember(bvid) {
        com.android.purebilibili.core.util.HomeCoverReturnPrefetchRegistry.snapshot()
            .firstOrNull { it.bvid == bvid.trim() }
    }
    // 只保存当前 entry 已确认的来源封面，避免返回结束前重新请求详情兜底封面。
    // 父子详情各自持有，不能在嵌套返回时接收另一个 entry 的封面身份。
    var retainedStationaryCoverSource by remember(bvid, sourceRouteForSharedElement) {
        mutableStateOf<VideoDetailResidentCoverSource?>(null)
    }
    val residentCoverSource = remember(
        miuixCoverSnapshot,
        clickCoverSnapshot,
        homePrefetchCover,
        coverUrl,
        bvid,
        retainedStationaryCoverSource,
    ) {
        resolveVideoDetailResidentCoverSource(
            sourceChromeSnapshot = miuixCoverSnapshot,
            clickChromeSnapshot = clickCoverSnapshot,
            prefetchUrl = homePrefetchCover?.url,
            prefetchCacheKey = homePrefetchCover?.cacheKey,
            prefetchDecodeWidthPx = homePrefetchCover?.decodeWidthPx ?: 0,
            prefetchDecodeHeightPx = homePrefetchCover?.decodeHeightPx ?: 0,
            routeCoverUrl = coverUrl,
            bvid = bvid,
            retainedStationarySource = retainedStationaryCoverSource,
        )
    }
    SideEffect {
        if ((!miuixCoverSnapshot?.coverUrl.isNullOrBlank() ||
                !clickCoverSnapshot?.coverUrl.isNullOrBlank()) &&
            residentCoverSource != retainedStationaryCoverSource
        ) {
            retainedStationaryCoverSource = residentCoverSource
        }
    }
    val hasDecodedResidentReturnCoverState = remember(residentCoverSource) {
        mutableStateOf(false)
    }
    return VideoDetailResidentCoverState(
        miuixVisualAssetsActive = miuixVisualAssetsActive,
        residentCoverSource = residentCoverSource,
        hasResidentReturnCover = residentCoverSource != null,
        hasDecodedResidentReturnCoverState = hasDecodedResidentReturnCoverState,
        detailContentReadyForLiveReturnMorph = shouldTreatVideoDetailContentReadyForLiveReturnMorph(
            hasSuccessfulDetailContent = uiState is VideoPlaybackUiState.Success,
        ),
    )
}

@Composable
private fun VideoDetailReturnLifecycleEffects(
    currentBvid: String,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    isExitTransitionInProgress: Boolean,
    isActuallyLeaving: Boolean,
    isCommittedCardReturn: Boolean,
    keepLoadedContentForBackPreview: Boolean,
    predictiveBackCancelRecoveryGeneration: Int,
    isReturningFromDetail: Boolean,
    onClearReturningFromDetail: () -> Unit,
    restoreStatusBar: () -> Unit,
    topBarActionHandler: android.os.Handler,
    pendingTopBarActionRunnableState: MutableState<Runnable?>,
    isScreenActiveState: MutableState<Boolean>,
    forceCoverOnlyOnReturnState: MutableState<Boolean>,
    systemBarsReapplyGenerationState: androidx.compose.runtime.MutableIntState,
) {
    LaunchedEffect(isExitTransitionInProgress, isActuallyLeaving, isCommittedCardReturn) {
        if (shouldRestoreSystemBarsDuringVideoDetailExitTransition(
                isExitTransitionInProgress = isExitTransitionInProgress,
                isActuallyLeaving = isActuallyLeaving,
                isCommittedCardReturn = isCommittedCardReturn,
            )
        ) {
            isScreenActiveState.value = false
            restoreStatusBar()
            return@LaunchedEffect
        }
        if (
            shouldReactivateVideoDetailSystemBarsAfterCancelledExit(
                isExitTransitionInProgress = isExitTransitionInProgress,
                isActuallyLeaving = isActuallyLeaving,
                isScreenActive = isScreenActiveState.value,
            )
        ) {
            isScreenActiveState.value = true
            systemBarsReapplyGenerationState.intValue += 1
        }
    }

    var wasKeepLoadedContentForBackPreview by remember(currentBvid) {
        mutableStateOf(keepLoadedContentForBackPreview)
    }
    LaunchedEffect(keepLoadedContentForBackPreview, isActuallyLeaving) {
        if (
            shouldReapplyVideoDetailSystemBarsAfterBecomingTop(
                wasKeepLoadedContentForBackPreview = wasKeepLoadedContentForBackPreview,
                keepLoadedContentForBackPreview = keepLoadedContentForBackPreview,
                isActuallyLeaving = isActuallyLeaving,
            )
        ) {
            isScreenActiveState.value = true
            systemBarsReapplyGenerationState.intValue += 1
        }
        wasKeepLoadedContentForBackPreview = keepLoadedContentForBackPreview
    }

    LaunchedEffect(predictiveBackCancelRecoveryGeneration) {
        if (predictiveBackCancelRecoveryGeneration <= 0) return@LaunchedEffect
        isScreenActiveState.value = true
        systemBarsReapplyGenerationState.intValue += 1
    }

    LaunchedEffect(currentBvid) {
        pendingTopBarActionRunnableState.value?.let(topBarActionHandler::removeCallbacks)
        pendingTopBarActionRunnableState.value = null
        isScreenActiveState.value = true
        forceCoverOnlyOnReturnState.value = false
        if (shouldClearStaleReturningStateOnVideoDetailEnter(isReturningFromDetail)) {
            onClearReturningFromDetail()
        }
    }

    DisposableEffect(lifecycleOwner, currentBvid) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_START) {
                pendingTopBarActionRunnableState.value?.let(topBarActionHandler::removeCallbacks)
                pendingTopBarActionRunnableState.value = null
                isScreenActiveState.value = true
                forceCoverOnlyOnReturnState.value = false
                if (shouldClearStaleReturningStateOnVideoDetailEnter(isReturningFromDetail)) {
                    onClearReturningFromDetail()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
}

private class VideoDetailPortraitSyncState(
    val useSharedPortraitPlayer: Boolean,
    val portraitPagerMotionSpec: StandalonePortraitPagerMotionSpec,
    val shouldAnimatePortraitPager: Boolean,
    val inlinePlayerAlpha: State<Float>,
    val inlinePlayerScale: State<Float>,
    val portraitSyncSnapshotBvidState: MutableState<String?>,
    val portraitSyncSnapshotCidState: MutableLongState,
    val portraitSyncSnapshotPositionMsState: MutableLongState,
    val hasPendingPortraitSyncState: MutableState<Boolean>,
    val hasDeferredPortraitRestoreAfterExternalNavigationState: MutableState<Boolean>,
    val pendingMainReloadBvidAfterPortraitState: MutableState<String?>,
    val portraitPendingSelectionBvidState: MutableState<String?>,
    val playbackSessionActiveForMorph: Boolean,
    val portraitExitFrame: com.android.purebilibili.feature.video.ui.section.PortraitExitFrame,
    val portraitTransitionHandoff: com.android.purebilibili.feature.video.ui.section.PortraitTransitionHandoffState,
    val portraitFullscreenGeometry: PortraitInWindowFullscreenGeometry,
)

@Composable
private fun rememberVideoDetailPortraitSyncState(
    currentBvid: String,
    playbackTargetCid: Long,
    directPortraitEntryFromRoute: Boolean,
    isPortraitFullscreen: Boolean,
    isPlaybackSessionActive: Boolean,
    sharedBoundsActive: Boolean,
    isExitTransitionInProgress: Boolean,
): VideoDetailPortraitSyncState {
    val useSharedPortraitPlayer = shouldUseSharedPlayerForPortraitFullscreen()
    val portraitPagerMotionSpec = remember {
        resolveStandalonePortraitPagerMotionSpec()
    }
    val shouldAnimatePortraitPager = remember(useSharedPortraitPlayer, directPortraitEntryFromRoute) {
        shouldAnimateStandalonePortraitPager(
            useSharedPlayer = useSharedPortraitPlayer,
            directPortraitEntry = directPortraitEntryFromRoute
        )
    }
    val inlineReturnAnimMs = if (shouldAnimatePortraitPager) {
        portraitPagerMotionSpec.inlineReturnDurationMillis
    } else {
        0
    }
    val inlinePlayerAlpha = animateFloatAsState(
        targetValue = if (isPortraitFullscreen) 0f else 1f,
        animationSpec = tween(
            durationMillis = inlineReturnAnimMs,
            easing = AppMotionEasing.M1Standard
        ),
        label = "inline-player-alpha"
    )
    val inlinePlayerScale = animateFloatAsState(
        targetValue = if (isPortraitFullscreen) {
            portraitPagerMotionSpec.inlineReturnInitialScale
        } else {
            1f
        },
        animationSpec = tween(
            durationMillis = inlineReturnAnimMs,
            easing = AppMotionEasing.M1Standard
        ),
        label = "inline-player-return-scale"
    )
    val portraitSyncSnapshotBvidState = rememberSaveable { mutableStateOf<String?>(null) }
    val portraitSyncSnapshotCidState = remember { mutableLongStateOf(0L) }
    val portraitSyncSnapshotPositionMsState = remember { mutableLongStateOf(0L) }
    val hasPendingPortraitSyncState = remember { mutableStateOf(false) }
    val hasDeferredPortraitRestoreAfterExternalNavigationState = rememberSaveable { mutableStateOf(false) }
    val pendingMainReloadBvidAfterPortraitState = rememberSaveable { mutableStateOf<String?>(null) }
    val portraitPendingSelectionBvidState = rememberSaveable { mutableStateOf<String?>(null) }
    // 返回 morph 中栈已 pop 时 isVisible=false，仍须保活 surface，避免壳缩前半段黑掉。
    val playbackSessionActiveForMorph = shouldKeepPlaybackSessionActiveForSharedReturnMorph(
        isVisible = isPlaybackSessionActive,
        sharedBoundsActive = sharedBoundsActive,
        isExitTransitionInProgress = isExitTransitionInProgress,
    )
    val portraitExitScope = rememberCoroutineScope()
    val portraitExitFrame = remember(currentBvid, playbackTargetCid) {
        com.android.purebilibili.feature.video.ui.section.PortraitExitFrame(portraitExitScope)
    }
    val portraitTransitionHandoff = com.android.purebilibili.feature.video.ui.section
        .rememberPortraitTransitionHandoffState()
    val portraitFullscreenGeometry = remember(currentBvid) { PortraitInWindowFullscreenGeometry() }
    return VideoDetailPortraitSyncState(
        useSharedPortraitPlayer = useSharedPortraitPlayer,
        portraitPagerMotionSpec = portraitPagerMotionSpec,
        shouldAnimatePortraitPager = shouldAnimatePortraitPager,
        inlinePlayerAlpha = inlinePlayerAlpha,
        inlinePlayerScale = inlinePlayerScale,
        portraitSyncSnapshotBvidState = portraitSyncSnapshotBvidState,
        portraitSyncSnapshotCidState = portraitSyncSnapshotCidState,
        portraitSyncSnapshotPositionMsState = portraitSyncSnapshotPositionMsState,
        hasPendingPortraitSyncState = hasPendingPortraitSyncState,
        hasDeferredPortraitRestoreAfterExternalNavigationState = hasDeferredPortraitRestoreAfterExternalNavigationState,
        pendingMainReloadBvidAfterPortraitState = pendingMainReloadBvidAfterPortraitState,
        portraitPendingSelectionBvidState = portraitPendingSelectionBvidState,
        playbackSessionActiveForMorph = playbackSessionActiveForMorph,
        portraitExitFrame = portraitExitFrame,
        portraitTransitionHandoff = portraitTransitionHandoff,
        portraitFullscreenGeometry = portraitFullscreenGeometry,
    )
}
