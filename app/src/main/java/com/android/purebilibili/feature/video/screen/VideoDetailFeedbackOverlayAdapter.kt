package com.android.purebilibili.feature.video.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppIcons
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppModalPresentation
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.android.purebilibili.feature.video.share.VideoShareFeedbackEvents
import com.android.purebilibili.feature.video.viewmodel.VideoActionIndicator
import com.android.purebilibili.core.ui.rememberAppShareIcon
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.feature.video.ui.feedback.LikeBurstAnchorRegistry
import com.android.purebilibili.feature.video.ui.components.LikeBurstAnimation
import com.android.purebilibili.feature.video.ui.components.PlaybackHttp3Notice
import com.android.purebilibili.feature.video.ui.components.TripleSuccessAnimation
import com.android.purebilibili.feature.video.ui.components.VideoActionFeedbackHost
import com.android.purebilibili.feature.video.ui.feedback.TripleCelebrationPlacement
import com.android.purebilibili.feature.video.ui.feedback.VideoFeedbackAnchor
import com.android.purebilibili.feature.video.ui.feedback.resolveQualityReminderPlacement
import com.android.purebilibili.feature.video.ui.feedback.resolveLikeBurstPlacement
import com.android.purebilibili.feature.video.ui.feedback.resolveTripleCelebrationPlacement
import com.android.purebilibili.feature.video.ui.feedback.resolveVideoFeedbackPlacement
import com.android.purebilibili.feature.video.viewmodel.PlayerToastPresentation
import com.android.purebilibili.feature.video.viewmodel.VideoEngagementUiState
import com.android.purebilibili.feature.video.viewmodel.VideoEngagementViewModel
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackViewModel
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BoxScope.VideoDetailFeedbackOverlayAdapter(
    playbackViewModel: VideoPlaybackViewModel,
    engagementViewModel: VideoEngagementViewModel,
    engagementState: VideoEngagementUiState,
    playbackEventState: VideoDetailPlaybackEventState,
    snackbarHostState: androidx.compose.material3.SnackbarHostState,
    hazeState: HazeState,
    isFullscreenMode: Boolean,
    isLandscape: Boolean,
    reducedMotion: Boolean,
    http3NoticeEnabled: Boolean,
) {
    val feedbackBottomInsetDp = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
        .value
        .roundToInt() + if (isFullscreenMode) 24 else 20
    val feedbackPlacement = resolveVideoFeedbackPlacement(
        isFullscreen = isFullscreenMode,
        isLandscape = isLandscape,
        bottomInsetDp = feedbackBottomInsetDp,
    )
    val safePadding = WindowInsets.safeDrawing.union(WindowInsets.ime).asPaddingValues()
    val safeEndPadding = safePadding.calculateEndPadding(LocalLayoutDirection.current)
    val likeBurstPlacement = resolveLikeBurstPlacement(safePadding.calculateBottomPadding().value.roundToInt())
    val window = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current.windowSizeClass
    val availableHeight = window.heightDp.value - safePadding.calculateTopPadding().value -
        likeBurstPlacement.bottomInsetDp
    val availableWidth = window.widthDp.value - safePadding.calculateLeftPadding(LocalLayoutDirection.current).value -
        safePadding.calculateRightPadding(LocalLayoutDirection.current).value - 32f
    val hasFeedbackSpace = availableHeight >= 96f && availableWidth >= 96f
    val likeSize = if (reducedMotion) 72.dp else 88.dp
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, engagementViewModel) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            VideoShareFeedbackEvents.events.collect { engagementViewModel.showShareFeedback(it) }
        }
    }
    LaunchedEffect(hasFeedbackSpace, engagementState.likeBurstVisible, engagementState.tripleCelebrationId, engagementState.actionIndicatorId) {
        if (!hasFeedbackSpace) {
            if (engagementState.likeBurstVisible) engagementViewModel.dismissLikeBurst()
            engagementViewModel.dismissActionIndicator(engagementState.actionIndicatorId)
            engagementViewModel.cancelTripleCelebration(engagementState.tripleCelebrationId)
        }
    }
    if ((engagementState.likeBurstVisible || engagementState.actionIndicator != null) && hasFeedbackSpace) {
        // 即时反馈显示在互动图标上方。
        val likeIconBounds = LikeBurstAnchorRegistry.likeIcon.bounds
        val density = LocalDensity.current
        val feedbackSizePx = with(density) { likeSize.toPx() }
        val configuration = LocalConfiguration.current
        val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
        val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
        val topSafePx = with(density) { safePadding.calculateTopPadding().toPx() }
        val bottomSafePx = with(density) { safePadding.calculateBottomPadding().toPx() }
        val sideSafePx = with(density) { safeEndPadding.toPx() }
        val horizontalLeadPx = with(density) { 4.dp.toPx() }
        val verticalOverlapPx = with(density) { 12.dp.toPx() }
        val anchoredOffset: IntOffset? = likeIconBounds?.let { bounds ->
            val x = bounds.right - feedbackSizePx / 2f + horizontalLeadPx
            val y = bounds.top - feedbackSizePx + verticalOverlapPx
            IntOffset(
                x.roundToInt()
                    .coerceIn(
                        sideSafePx.roundToInt(),
                        (screenWidthPx - sideSafePx - feedbackSizePx).roundToInt().coerceAtLeast(sideSafePx.roundToInt())
                    ),
                y.roundToInt()
                    .coerceAtLeast(topSafePx.roundToInt())
                    .coerceAtMost((screenHeightPx - bottomSafePx - feedbackSizePx).roundToInt())
            )
        }
        Box(
            modifier = if (anchoredOffset != null) {
                Modifier
                    .align(Alignment.TopStart)
                    .offset { anchoredOffset }
            } else {
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = safeEndPadding + likeBurstPlacement.sideInsetDp.dp,
                        bottom = likeBurstPlacement.bottomInsetDp.dp
                    )
            },
        ) {
            // 以事件 ID 为 key：连续点赞时（visible 保持 true）也强制重挂、重播动画，
            // 同时旧实例的延迟 onFinished 不会误关新一次动画。
            val action = engagementState.actionIndicator
            key(action, engagementState.actionIndicatorId, engagementState.likeBurstId) {
                if (action == null) {
                    LikeBurstAnimation(
                        visible = true,
                        reducedMotion = reducedMotion,
                        size = likeSize,
                        onAnimationEnd = { engagementViewModel.dismissLikeBurst(engagementState.likeBurstId) },
                    )
                } else {
                    LaunchedEffect(engagementState.actionIndicatorId) {
                        delay(if (reducedMotion) 400L else 800L)
                        engagementViewModel.dismissActionIndicator(engagementState.actionIndicatorId)
                    }
                    Box(Modifier.size(likeSize), contentAlignment = Alignment.Center) {
                        AppIcon(
                            imageVector = when (action) {
                                VideoActionIndicator.DISLIKE -> Icons.Filled.ThumbDown
                                VideoActionIndicator.SHARE -> rememberAppShareIcon()
                                VideoActionIndicator.COIN -> AppIcons.BiliCoin
                            },
                            contentDescription = null,
                            tint = AppContentColors.accent(),
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }
        }
    }

    val tripleCelebrationPlacement = resolveTripleCelebrationPlacement(
        isFullscreen = isFullscreenMode,
        isLandscape = isLandscape,
    )
    if (engagementState.tripleCelebrationVisible && hasFeedbackSpace) {
        Box(
            modifier = Modifier
                .align(
                    when (tripleCelebrationPlacement) {
                        TripleCelebrationPlacement.CenterOverlay -> Alignment.Center
                        TripleCelebrationPlacement.BottomTrailing -> Alignment.BottomEnd
                    },
                )
                .padding(
                    end = safeEndPadding + 16.dp,
                    bottom = likeBurstPlacement.bottomInsetDp.dp
                ),
        ) {
            key(engagementState.tripleCelebrationId) {
                TripleSuccessAnimation(
                    visible = true,
                    reducedMotion = reducedMotion,
                    onAnimationEnd = {
                        engagementViewModel.completeTripleCelebration(engagementState.tripleCelebrationId)
                    },
                )
            }
        }
    }

    val popupMessage = playbackEventState.popupMessage
    val activeFeedbackPlacement = if (
        popupMessage?.presentation == PlayerToastPresentation.CenteredHighlight
    ) {
        resolveQualityReminderPlacement()
    } else {
        feedbackPlacement
    }
    val feedbackContext = androidx.compose.ui.platform.LocalContext.current
    val feedbackHintScale by com.android.purebilibili.core.store.SettingsManager
        .getLongPressSpeedHintScale(feedbackContext)
        .collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.store.SettingsManager
                .getLongPressSpeedHintScaleSync(feedbackContext)
        )
    val feedbackHintAlpha by com.android.purebilibili.core.store.SettingsManager
        .getLongPressSpeedHintAlpha(feedbackContext)
        .collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.store.SettingsManager
                .getLongPressSpeedHintAlphaSync(feedbackContext)
        )
    VideoActionFeedbackHost(
        message = popupMessage?.message,
        visible = popupMessage != null,
        placement = activeFeedbackPlacement,
        hazeState = hazeState,
        scale = feedbackHintScale,
        backgroundAlphaOverride = feedbackHintAlpha,
    )

    PlaybackHttp3Notice(
        enabled = http3NoticeEnabled && popupMessage == null && !engagementState.tripleCelebrationVisible,
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = safeEndPadding + 16.dp, bottom = feedbackBottomInsetDp.dp),
    )

    LaunchedEffect(playbackViewModel) {
        playbackViewModel.coverSavedShareEvents.collect { (title, coverUrl) ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = feedbackContext.getString(R.string.w10v_cover_saved),
                actionLabel = feedbackContext.getString(R.string.w10v_share),
                duration = androidx.compose.material3.SnackbarDuration.Short,
            )
            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_SUBJECT, title)
                    putExtra(android.content.Intent.EXTRA_TEXT, "$title\n$coverUrl")
                }
                feedbackContext.startActivity(
                    android.content.Intent.createChooser(shareIntent, feedbackContext.getString(R.string.w10v_share_video_cover))
                )
            }
        }
    }
    com.android.purebilibili.core.ui.components.AppSnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = feedbackBottomInsetDp.dp),
    )

    val resumePlaybackSuggestion by playbackViewModel.resumePlaybackSuggestion.collectAsStateWithLifecycle()
    resumePlaybackSuggestion?.let { suggestion ->
        AppModalBottomSheet(
            onDismissRequest = playbackViewModel::dismissResumePlaybackSuggestion,
            presentationOverride = AppModalPresentation.BottomSheet,
            modifier = Modifier.widthIn(max = 560.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(
                    text = stringResource(R.string.w10v_last_played_at_fmt, FormatUtils.formatDuration(suggestion.positionMs)),
                    style = MaterialTheme.typography.titleLarge,
                )
                AppText(
                    text = suggestion.targetLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppTextButton(onClick = playbackViewModel::dismissResumePlaybackSuggestion) {
                        AppText(stringResource(R.string.w10v_later))
                    }
                    AppPrimaryButton(
                        text = stringResource(R.string.w10v_continue_playing),
                        onClick = playbackViewModel::continueResumePlaybackSuggestion,
                    )
                }
            }
        }
    }
}
