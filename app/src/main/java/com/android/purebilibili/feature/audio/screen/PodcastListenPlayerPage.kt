package com.android.purebilibili.feature.audio.screen

import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import android.view.LayoutInflater
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateBounds
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.android.purebilibili.R
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppExactTouchTargets
import com.android.purebilibili.core.ui.components.AppGlassMenu
import com.android.purebilibili.core.ui.components.AppGlassMenuAnchor
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.LocalAppGlassMenuBackdrop
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.components.appElasticPress
import com.android.purebilibili.core.ui.components.appScrollBoundaryHaptics
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.core.ui.components.rememberFollowActionWithConfirmation
import com.android.purebilibili.core.ui.foldable.FoldableHingePaneSide
import com.android.purebilibili.core.ui.foldable.foldableHingeDockParallax
import com.android.purebilibili.core.ui.foldable.foldableHingePaneParallax
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.motion.softLandingSpring
import com.android.purebilibili.core.ui.rememberAppChevronDownIcon
import com.android.purebilibili.core.ui.rememberAppLikeIcon
import com.android.purebilibili.core.ui.rememberAppShareIcon
import com.android.purebilibili.core.ui.rememberAppLikeFilledIcon
import com.android.purebilibili.core.util.AppHingeOrientation
import com.android.purebilibili.feature.audio.lyrics.LyricDocument
import com.android.purebilibili.feature.audio.lyrics.resolveActiveLyricIndex
import com.android.purebilibili.feature.audio.player.MusicPlayerUiState
import com.android.purebilibili.feature.audio.player.MusicQueueItemUi
import com.android.purebilibili.feature.home.components.LiquidGlassTuning
import com.android.purebilibili.feature.home.components.biliPaiFloatingDockShell
import com.android.purebilibili.feature.home.components.resolveBiliPaiBottomBarContainerColor
import com.android.purebilibili.feature.video.player.PlayMode
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.components.withTabularNumbers
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.blur.Backdrop as MiuixBackdrop

/**
 * 顶栏模式切换胶囊（如「听视频 ▾」），复用玻璃菜单与原生弹窗双路径。
 */
@Composable
internal fun PodcastModeSwitcherTitle(
    currentStyle: SettingsManager.MusicPlayerUiStyle,
    onSelectStyle: (SettingsManager.MusicPlayerUiStyle) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    podcastVideoPreviewEnabled: Boolean = false,
    onPodcastVideoPreviewChange: ((Boolean) -> Unit)? = null,
    glassEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    modifier: Modifier = Modifier,
) {
    AppGlassMenuAnchor(
        onOpen = { onExpandedChange(true) },
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .appActionClickable { onExpandedChange(true) }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppText(
                text = stringResource(R.string.w9u_podcast_listen_title),
                color = MusicContentColor,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            AppIcon(
                imageVector = rememberAppChevronDownIcon(),
                contentDescription = stringResource(R.string.w9u_podcast_switch_style_cd),
                tint = MusicContentColor.copy(alpha = 0.84f),
                modifier = Modifier.size(18.dp),
            )
        }
        val showVideoPreviewToggle = currentStyle == SettingsManager.MusicPlayerUiStyle.PODCAST &&
            onPodcastVideoPreviewChange != null
        PodcastAnchoredOptionMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            title = stringResource(R.string.w9u_music_menu_player_ui_style),
            options = SettingsManager.MusicPlayerUiStyle.entries.map { style ->
                PodcastMenuOption(value = style, label = style.localizedLabel())
            },
            selectedValue = currentStyle,
            onSelect = { style ->
                onExpandedChange(false)
                onSelectStyle(style)
            },
            footerContent = if (showVideoPreviewToggle) {
                {
                    androidx.compose.material3.HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = AppContentColors.secondaryText().copy(alpha = 0.16f),
                    )
                    AppDropdownMenuItem(
                        text = {
                            Column {
                                AppText(
                                    text = stringResource(R.string.w9u_podcast_card_media),
                                    color = AppContentColors.primaryText(),
                                    fontWeight = FontWeight.Medium,
                                )
                                AppText(
                                    text = stringResource(
                                        if (podcastVideoPreviewEnabled) R.string.w9u_podcast_current_video_preview
                                        else R.string.w9u_podcast_current_cover_only
                                    ),
                                    color = AppContentColors.secondaryText(),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        },
                        onClick = {
                            onExpandedChange(false)
                            onPodcastVideoPreviewChange?.invoke(!podcastVideoPreviewEnabled)
                        },
                    )
                }
            } else null,
            glassEnabled = glassEnabled,
            miuixBackdrop = miuixBackdrop,
            fallbackAlignment = PopupPositionProvider.Align.Start,
        )
    }
}

private data class PodcastMenuOption<T>(
    val value: T,
    val label: String,
)

@Composable
private fun <T> PodcastAnchoredOptionMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    options: List<PodcastMenuOption<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    footerContent: (@Composable () -> Unit)? = null,
    glassEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    fallbackAlignment: PopupPositionProvider.Align,
) {
    val glassMenu = glassEnabled && com.android.purebilibili.core.ui.components.appGlassMenuAvailable()
    CompositionLocalProvider(
        LocalAppGlassMenuBackdrop provides
            (miuixBackdrop.takeIf { glassEnabled } ?: LocalAppGlassMenuBackdrop.current),
    ) {
        if (glassMenu) {
            AppGlassMenu(
                expanded = expanded,
                onDismissRequest = onDismissRequest,
                title = title,
            ) {
                Column {
                    options.forEach { option ->
                        val selected = option.value == selectedValue
                        AppDropdownMenuItem(
                            text = {
                                AppText(
                                    text = option.label,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            },
                            trailingIcon = if (selected) {
                                {
                                    AppIcon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = stringResource(R.string.w9u_podcast_selected_cd),
                                        tint = AppContentColors.accent(),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else null,
                            onClick = { onSelect(option.value) },
                        )
                    }
                    footerContent?.invoke()
                }
            }
        } else {
            com.android.purebilibili.core.ui.components.AppDropdownMenu(
                expanded = expanded,
                onDismissRequest = onDismissRequest,
                enableGlass = false,
                miuixAlignment = fallbackAlignment,
                miuixEnableWindowDim = false,
                modifier = Modifier.widthIn(min = 148.dp, max = 240.dp),
            ) {
                options.forEach { option ->
                    val selected = option.value == selectedValue
                    AppDropdownMenuItem(
                        text = {
                            AppText(
                                text = option.label,
                                color = AppContentColors.primaryText(),
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        },
                        trailingIcon = if (selected) {
                            {
                                AppIcon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = stringResource(R.string.w9u_podcast_selected_cd),
                                    tint = AppContentColors.accent(),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        } else null,
                        onClick = { onSelect(option.value) },
                    )
                }
                footerContent?.invoke()
            }
        }
    }
}

/**
 * 播客随听纵向滑动容器：支持上下滑动切换队列/推荐视频，以及播完/切曲时与当前分页保持连贯的上下滑入过渡。
 */
@Composable
internal fun PodcastListenVerticalFeed(
    queue: List<MusicQueueItemUi>,
    currentIndex: Int,
    state: MusicPlayerUiState,
    artworkBitmap: ImageBitmap?,
    chromeSpec: MusicPlayerChromeSpec,
    glassEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    liquidGlassTuning: LiquidGlassTuning,
    glassTintColor: Color,
    isDarkEnvironment: Boolean,
    reduceMotion: Boolean,
    isLiked: Boolean,
    isLikeStatusKnown: Boolean,
    isFavorited: Boolean,
    isFollowing: Boolean,
    followStatusKnown: Boolean,
    sleepTimerValue: String?,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onQueueItemSelected: (Int) -> Unit,
    onPlayModeChange: (PlayMode) -> Unit,
    onShuffleEnabledChange: (Boolean) -> Unit,
    onLikeClick: (() -> Unit)?,
    onCommentsClick: (() -> Unit)?,
    onFavoriteClick: (() -> Unit)?,
    onShareClick: (() -> Unit)?,
    onSpeedClick: (() -> Unit)?,
    onSpeedSelected: ((Float) -> Unit)? = null,
    onSleepTimerClick: (() -> Unit)?,
    onQueueClick: () -> Unit,
    onFollowClick: (() -> Unit)?,
    onAuthorClick: (() -> Unit)? = null,
    onOpenLyrics: (() -> Unit)? = null,
    showSubtitleOverlay: Boolean = true,
    includeArtwork: Boolean = true,
    isExpandedLayout: Boolean = false,
    isCompactLandscape: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val safeQueueSize = queue.size.coerceAtLeast(1)
    val safeTargetIndex = currentIndex.coerceIn(0, safeQueueSize - 1)
    val verticalPagerState = rememberPagerState(
        initialPage = safeTargetIndex,
        pageCount = { safeQueueSize },
    )
    var lastReportedSettledIndex by remember { mutableIntStateOf(safeTargetIndex) }
    var suppressNextExternalSyncIndex by remember { mutableStateOf<Int?>(null) }
    val jumpSlideOffsetFraction = remember { Animatable(0f) }
    val jumpSlideAnimationSpec = AppMotionTokens.emphasizedSpec<Float>()
    val currentTargetIndexState = rememberUpdatedState(safeTargetIndex)
    val currentQueueSizeState = rememberUpdatedState(safeQueueSize)

    LaunchedEffect(verticalPagerState) {
        snapshotFlow {
            Triple(
                verticalPagerState.isScrollInProgress,
                verticalPagerState.settledPage,
                currentTargetIndexState.value,
            )
        }
            .distinctUntilChanged()
            .filter { (isScrolling, _, _) -> !isScrolling }
            .collect { (_, settledPage, activeTargetIndex) ->
                if (settledPage in 0 until currentQueueSizeState.value &&
                    settledPage != lastReportedSettledIndex &&
                    settledPage != activeTargetIndex
                ) {
                    lastReportedSettledIndex = settledPage
                    suppressNextExternalSyncIndex = settledPage
                    onQueueItemSelected(settledPage)
                }
            }
    }

    LaunchedEffect(safeTargetIndex, safeQueueSize) {
        if (verticalPagerState.isScrollInProgress) {
            snapshotFlow { verticalPagerState.isScrollInProgress }.first { !it }
        }
        if (suppressNextExternalSyncIndex == safeTargetIndex) {
            suppressNextExternalSyncIndex = null
            return@LaunchedEffect
        }
        suppressNextExternalSyncIndex = null
        val decision = resolvePodcastVerticalSyncDecision(
            currentPage = verticalPagerState.currentPage,
            targetIndex = safeTargetIndex,
            itemCount = safeQueueSize,
        )
        lastReportedSettledIndex = safeTargetIndex
        when (decision.action) {
            PodcastVerticalSyncAction.NONE -> Unit
            PodcastVerticalSyncAction.ANIMATE_ADJACENT -> {
                if (reduceMotion) {
                    verticalPagerState.scrollToPage(safeTargetIndex)
                } else {
                    verticalPagerState.animateScrollToPage(
                        page = safeTargetIndex,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                }
            }
            PodcastVerticalSyncAction.SNAP_WITH_DIRECTIONAL_SLIDE -> {
                verticalPagerState.scrollToPage(safeTargetIndex)
                if (!reduceMotion && decision.directionSign != 0) {
                    jumpSlideOffsetFraction.snapTo(decision.directionSign * 0.35f)
                    jumpSlideOffsetFraction.animateTo(
                        targetValue = 0f,
                        animationSpec = jumpSlideAnimationSpec,
                    )
                } else {
                    jumpSlideOffsetFraction.snapTo(0f)
                }
            }
        }
    }

    VerticalPager(
        state = verticalPagerState,
        key = { page -> queue.getOrNull(page)?.stableId ?: "podcast_slot_$page" },
        modifier = modifier
            .fillMaxSize()
            .appScrollBoundaryHaptics(verticalPagerState),
    ) { page ->
        val item = queue.getOrNull(page)
        val isActiveSlot = page == safeTargetIndex
        val pageState = if (isActiveSlot || item == null) {
            state
        } else {
            MusicPlayerUiState(
                title = item.title,
                artist = item.artist,
                coverUrl = item.coverUrl,
                isLoading = false,
                isPlaying = false,
                isBuffering = false,
                positionMs = 0L,
                durationMs = 0L,
                playMode = state.playMode,
                shuffleEnabled = state.shuffleEnabled,
                playbackSpeed = state.playbackSpeed,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val pageOffset = (verticalPagerState.currentPage - page) +
                        verticalPagerState.currentPageOffsetFraction
                    val visual = resolvePodcastVerticalPageVisualState(pageOffset)
                    scaleX = visual.scale
                    scaleY = visual.scale
                    alpha = visual.alpha
                    if (isActiveSlot) {
                        translationY = size.height * jumpSlideOffsetFraction.value
                    }
                },
        ) {
            PodcastListenPlayerPage(
                state = pageState,
                artworkBitmap = if (isActiveSlot) artworkBitmap else null,
                chromeSpec = chromeSpec,
                glassEnabled = glassEnabled,
                miuixBackdrop = miuixBackdrop,
                liquidGlassTuning = liquidGlassTuning,
                glassTintColor = glassTintColor,
                isDarkEnvironment = isDarkEnvironment,
                reduceMotion = reduceMotion,
                isLiked = if (isActiveSlot) isLiked else false,
                isLikeStatusKnown = if (isActiveSlot) isLikeStatusKnown else false,
                isFavorited = if (isActiveSlot) isFavorited else false,
                isFollowing = if (isActiveSlot) isFollowing else false,
                followStatusKnown = if (isActiveSlot) followStatusKnown else false,
                sleepTimerValue = if (isActiveSlot) sleepTimerValue else null,
                onPlayPause = if (isActiveSlot) onPlayPause else ({}),
                onSeek = if (isActiveSlot) onSeek else ({}),
                onPlayModeChange = onPlayModeChange,
                onShuffleEnabledChange = onShuffleEnabledChange,
                onLikeClick = if (isActiveSlot) onLikeClick else null,
                onCommentsClick = if (isActiveSlot) onCommentsClick else null,
                onFavoriteClick = if (isActiveSlot) onFavoriteClick else null,
                onShareClick = if (isActiveSlot) onShareClick else null,
                onSpeedClick = if (isActiveSlot) onSpeedClick else null,
                onSpeedSelected = if (isActiveSlot) onSpeedSelected else null,
                onSleepTimerClick = if (isActiveSlot) onSleepTimerClick else null,
                onQueueClick = onQueueClick,
                onFollowClick = if (isActiveSlot) onFollowClick else null,
                onAuthorClick = if (isActiveSlot) onAuthorClick else null,
                onOpenLyrics = if (isActiveSlot) onOpenLyrics else null,
                showSubtitleOverlay = showSubtitleOverlay,
                includeArtwork = includeArtwork,
                isExpandedLayout = isExpandedLayout,
                isCompactLandscape = isCompactLandscape,
                isActiveSlot = isActiveSlot,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * 折叠屏横向铰链桌面态（Tabletop）专属播客布局：上半屏展示封面与字幕/歌词，下半屏避让铰链并展示互动、进度与五键控制。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun PodcastTabletopPlayerLayout(
    state: MusicPlayerUiState,
    artworkBitmap: ImageBitmap?,
    glassEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    liquidGlassTuning: LiquidGlassTuning,
    isDarkEnvironment: Boolean,
    reduceMotion: Boolean,
    isLiked: Boolean,
    isLikeStatusKnown: Boolean,
    isFavorited: Boolean,
    isFollowing: Boolean,
    followStatusKnown: Boolean,
    sleepTimerValue: String?,
    availableWidthDp: Int,
    hingeStartDp: Int?,
    hingeEndDp: Int?,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onPlayModeChange: (PlayMode) -> Unit,
    onShuffleEnabledChange: (Boolean) -> Unit,
    onLikeClick: (() -> Unit)?,
    onCommentsClick: (() -> Unit)?,
    onFavoriteClick: (() -> Unit)?,
    onShareClick: (() -> Unit)?,
    onSpeedClick: (() -> Unit)?,
    onSpeedSelected: ((Float) -> Unit)? = null,
    onSleepTimerClick: (() -> Unit)?,
    onQueueClick: () -> Unit,
    onFollowClick: (() -> Unit)?,
    onAuthorClick: (() -> Unit)? = null,
    lyricsContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabletopDensity = LocalDensity.current
    val positionState = LocalMusicPlaybackPositionState.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 40.dp, bottom = 8.dp),
    ) {
        val contentHeightDp = maxHeight.value.roundToInt()
        val topChromeOffsetDp = with(tabletopDensity) {
            WindowInsets.statusBars.getTop(this).toDp().value.roundToInt()
        } + 40
        val paneSizes = resolveMusicTabletopPaneSizes(
            availableHeightDp = contentHeightDp,
            hingeStartDp = hingeStartDp?.minus(topChromeOffsetDp),
            hingeEndDp = hingeEndDp?.minus(topChromeOffsetDp),
        )
        val upperHeight by animateDpAsState(
            targetValue = paneSizes.upperHeightDp.dp,
            animationSpec = if (reduceMotion) snap() else softLandingSpring(),
            label = "podcast_tabletop_upper_height",
        )
        val hingeGap by animateDpAsState(
            targetValue = paneSizes.hingeGapDp.dp,
            animationSpec = if (reduceMotion) snap() else softLandingSpring(),
            label = "podcast_tabletop_hinge_gap",
        )
        val lowerHeight by animateDpAsState(
            targetValue = paneSizes.lowerHeightDp.dp,
            animationSpec = if (reduceMotion) snap() else softLandingSpring(),
            label = "podcast_tabletop_lower_height",
        )
        LookaheadScope {
            val tabletopPaneBoundsModifier: Modifier = if (reduceMotion) {
                Modifier
            } else {
                Modifier.animateBounds(
                    lookaheadScope = this@LookaheadScope,
                    boundsTransform = { _, _ -> softLandingSpring() },
                )
            }
            val safeUpperHeight = upperHeight.coerceAtLeast(0.dp)
            val safeHingeGap = hingeGap.coerceAtLeast(0.dp)
            val safeLowerHeight = lowerHeight.coerceAtLeast(0.dp)
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(safeUpperHeight)
                        .then(tabletopPaneBoundsModifier)
                        .foldableHingePaneParallax(
                            side = FoldableHingePaneSide.Top,
                            enabled = !reduceMotion,
                            hingeOrientation = AppHingeOrientation.Horizontal,
                        )
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        PodcastMediaCard(
                            coverUrl = state.coverUrl,
                            bitmap = artworkBitmap,
                            isCurrentSlot = true,
                            isPlaying = state.isPlaying,
                            isLoading = state.isLoading,
                            playbackSpeed = state.playbackSpeed,
                            reduceMotion = reduceMotion,
                            isDarkEnvironment = isDarkEnvironment,
                            lyrics = state.lyrics,
                            fallbackPositionMs = state.positionMs,
                            onClick = onPlayPause,
                            onOpenLyrics = null,
                            showSubtitleOverlay = resolvePodcastCardSubtitleOverlayVisible(
                                overlayEnabledByUser = false,
                                hasAdjacentLyricsPane = true,
                            ),
                            isExpandedLayout = true,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        lyricsContent()
                    }
                }

                if (safeHingeGap > 0.dp) {
                    Spacer(Modifier.height(safeHingeGap))
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(safeLowerHeight)
                        .then(tabletopPaneBoundsModifier)
                        .foldableHingePaneParallax(
                            side = FoldableHingePaneSide.Bottom,
                            enabled = !reduceMotion,
                            hingeOrientation = AppHingeOrientation.Horizontal,
                        )
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PodcastCreatorAndTitleSection(
                            artist = state.artist,
                            ownerMid = state.ownerMid,
                            title = state.title,
                            description = state.description,
                            isFollowing = isFollowing,
                            followStatusKnown = followStatusKnown,
                            onFollowClick = onFollowClick,
                            onAuthorClick = onAuthorClick,
                            glassEnabled = glassEnabled,
                            miuixBackdrop = miuixBackdrop,
                            liquidGlassTuning = liquidGlassTuning,
                            isDarkEnvironment = isDarkEnvironment,
                        )
                        PodcastEngagementSpeedRow(
                            likeCount = state.likeCount,
                            commentCount = state.commentCount,
                            favoriteCount = state.favoriteCount,
                            shareCount = state.shareCount,
                            isLiked = isLiked,
                            isLikeStatusKnown = isLikeStatusKnown,
                            isFavorited = isFavorited,
                            playbackSpeed = state.playbackSpeed,
                            onLikeClick = onLikeClick,
                            onCommentsClick = onCommentsClick,
                            onFavoriteClick = onFavoriteClick,
                            onShareClick = onShareClick,
                            onSpeedClick = onSpeedClick,
                            onSpeedSelected = onSpeedSelected,
                            glassEnabled = glassEnabled,
                            miuixBackdrop = miuixBackdrop,
                            liquidGlassTuning = liquidGlassTuning,
                            isDarkEnvironment = isDarkEnvironment,
                        )
                        PodcastProgressSection(
                            state = state,
                            isActiveSlot = true,
                            onSeek = onSeek,
                        )
                        PodcastTransportBar(
                            state = state,
                            sleepTimerValue = sleepTimerValue,
                            glassEnabled = glassEnabled,
                            miuixBackdrop = miuixBackdrop,
                            liquidGlassTuning = liquidGlassTuning,
                            isDarkEnvironment = isDarkEnvironment,
                            reduceMotion = reduceMotion,
                            applyHingeDockParallax = false,
                            currentPositionProvider = { positionState?.value ?: state.positionMs },
                            onPlayPause = onPlayPause,
                            onSeek = onSeek,
                            onPlayModeChange = onPlayModeChange,
                            onShuffleEnabledChange = onShuffleEnabledChange,
                            onSleepTimerClick = onSleepTimerClick,
                            onQueueClick = onQueueClick,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 播客随听界面：居中圆角横屏封面（含实时字幕浮层）+ @作者与关注 + 可展开标题 + 点赞/评论/收藏/分享/倍速 + 进度条 + 顺序/15秒快退/播放暂停/15秒快进/定时五键底栏。
 */
@Composable
internal fun PodcastListenPlayerPage(
    state: MusicPlayerUiState,
    artworkBitmap: ImageBitmap?,
    chromeSpec: MusicPlayerChromeSpec,
    glassEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    liquidGlassTuning: LiquidGlassTuning,
    glassTintColor: Color,
    isDarkEnvironment: Boolean,
    reduceMotion: Boolean,
    isLiked: Boolean,
    isLikeStatusKnown: Boolean,
    isFavorited: Boolean,
    isFollowing: Boolean,
    followStatusKnown: Boolean,
    sleepTimerValue: String?,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onPlayModeChange: (PlayMode) -> Unit,
    onShuffleEnabledChange: (Boolean) -> Unit,
    onLikeClick: (() -> Unit)?,
    onCommentsClick: (() -> Unit)?,
    onFavoriteClick: (() -> Unit)?,
    onShareClick: (() -> Unit)?,
    onSpeedClick: (() -> Unit)?,
    onSpeedSelected: ((Float) -> Unit)? = null,
    onSleepTimerClick: (() -> Unit)?,
    onQueueClick: () -> Unit,
    onFollowClick: (() -> Unit)?,
    onAuthorClick: (() -> Unit)? = null,
    onOpenLyrics: (() -> Unit)? = null,
    showSubtitleOverlay: Boolean = true,
    includeArtwork: Boolean = true,
    isExpandedLayout: Boolean = false,
    isCompactLandscape: Boolean = false,
    isActiveSlot: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val positionState = LocalMusicPlaybackPositionState.current
    val horizontalPadding = if (isExpandedLayout) 16.dp else chromeSpec.horizontalPaddingDp.dp
    val topPadding = when {
        isCompactLandscape -> 0.dp
        isExpandedLayout -> 36.dp
        else -> 56.dp
    }
    val bottomPadding = if (isExpandedLayout) 16.dp else 18.dp

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(if (!isExpandedLayout && !isCompactLandscape) Modifier.statusBarsPadding() else Modifier)
            .then(if (isCompactLandscape) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .then(if (isExpandedLayout) Modifier else Modifier.navigationBarsPadding())
            .padding(
                start = horizontalPadding,
                top = topPadding,
                end = horizontalPadding,
                bottom = bottomPadding,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (isCompactLandscape) {
            Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
        } else {
            Arrangement.SpaceBetween
        },
    ) {
        if (includeArtwork) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                if (state.isLoading && state.coverUrl.isBlank()) {
                    AdaptiveLoadingIndicator(color = MusicContentColor)
                } else {
                    PodcastMediaCard(
                        coverUrl = state.coverUrl,
                        bitmap = artworkBitmap,
                        isCurrentSlot = isActiveSlot,
                        isPlaying = state.isPlaying,
                        isLoading = state.isLoading,
                        playbackSpeed = state.playbackSpeed,
                        reduceMotion = reduceMotion,
                        isDarkEnvironment = isDarkEnvironment,
                        lyrics = if (isActiveSlot) state.lyrics else null,
                        fallbackPositionMs = state.positionMs,
                        onClick = onPlayPause,
                        onOpenLyrics = if (isActiveSlot) onOpenLyrics else null,
                        showSubtitleOverlay = showSubtitleOverlay,
                        isExpandedLayout = isExpandedLayout,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isExpandedLayout) Modifier.widthIn(max = 420.dp) else Modifier),
            horizontalAlignment = Alignment.Start,
        ) {
            PodcastCreatorAndTitleSection(
                artist = state.artist,
                ownerMid = state.ownerMid,
                title = state.title,
                description = state.description,
                isFollowing = isFollowing,
                followStatusKnown = followStatusKnown,
                onFollowClick = onFollowClick,
                onAuthorClick = onAuthorClick,
                glassEnabled = glassEnabled,
                miuixBackdrop = miuixBackdrop,
                liquidGlassTuning = liquidGlassTuning,
                isDarkEnvironment = isDarkEnvironment,
            )

            Spacer(Modifier.height(14.dp))

            PodcastEngagementSpeedRow(
                likeCount = state.likeCount,
                commentCount = state.commentCount,
                favoriteCount = state.favoriteCount,
                shareCount = state.shareCount,
                isLiked = isLiked,
                isLikeStatusKnown = isLikeStatusKnown,
                isFavorited = isFavorited,
                playbackSpeed = state.playbackSpeed,
                onLikeClick = onLikeClick,
                onCommentsClick = onCommentsClick,
                onFavoriteClick = onFavoriteClick,
                onShareClick = onShareClick,
                onSpeedClick = onSpeedClick,
                onSpeedSelected = onSpeedSelected,
                glassEnabled = glassEnabled,
                miuixBackdrop = miuixBackdrop,
                liquidGlassTuning = liquidGlassTuning,
                isDarkEnvironment = isDarkEnvironment,
            )

            Spacer(Modifier.height(10.dp))

            PodcastProgressSection(
                state = state,
                isActiveSlot = isActiveSlot,
                onSeek = onSeek,
            )

            Spacer(Modifier.height(8.dp))

            PodcastTransportBar(
                state = state,
                sleepTimerValue = sleepTimerValue,
                glassEnabled = glassEnabled,
                miuixBackdrop = miuixBackdrop,
                liquidGlassTuning = liquidGlassTuning,
                isDarkEnvironment = isDarkEnvironment,
                reduceMotion = reduceMotion,
                currentPositionProvider = { positionState?.value ?: state.positionMs },
                onPlayPause = onPlayPause,
                onSeek = onSeek,
                onPlayModeChange = onPlayModeChange,
                onShuffleEnabledChange = onShuffleEnabledChange,
                onSleepTimerClick = onSleepTimerClick,
                onQueueClick = onQueueClick,
            )
        }
    }
}

/**
 * 播客随听居中媒体卡片：优先在有视频轨时用 TextureView 实时播放视频（支持圆角裁切与纵向分页变换），
 * 首帧就绪前或纯音频曲目保留封面兜底，并叠加底部实时字幕。
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun PodcastMediaCard(
    coverUrl: String,
    bitmap: ImageBitmap?,
    isCurrentSlot: Boolean,
    isPlaying: Boolean,
    isLoading: Boolean,
    playbackSpeed: Float,
    reduceMotion: Boolean,
    isDarkEnvironment: Boolean,
    lyrics: LyricDocument?,
    fallbackPositionMs: Long,
    onClick: () -> Unit,
    onOpenLyrics: (() -> Unit)?,
    showSubtitleOverlay: Boolean = true,
    isExpandedLayout: Boolean = false,
    fitInContainer: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(16.dp)
    val player = if (isCurrentSlot && !isLoading) LocalMusicPlaybackPlayer.current else null
    var videoSize by remember(player) { mutableStateOf(player?.videoSize ?: VideoSize.UNKNOWN) }
    var firstFrameRendered by remember(player) {
        mutableStateOf((player?.videoSize?.width ?: 0) > 0 && (player?.videoSize?.height ?: 0) > 0)
    }

    DisposableEffect(player) {
        if (player == null) {
            onDispose {}
        } else {
            videoSize = player.videoSize
            firstFrameRendered = player.videoSize.width > 0 && player.videoSize.height > 0
            val listener = object : Player.Listener {
                override fun onVideoSizeChanged(size: VideoSize) {
                    videoSize = size
                    if (size.width > 0 && size.height > 0) {
                        firstFrameRendered = true
                    }
                }

                override fun onRenderedFirstFrame() {
                    firstFrameRendered = true
                }
            }
            player.addListener(listener)
            onDispose {
                player.removeListener(listener)
            }
        }
    }

    val hasVideoFrame = player != null &&
        videoSize.width > 0 &&
        videoSize.height > 0 &&
        firstFrameRendered
    val cardAspectRatio = resolvePodcastMediaCardAspectRatio(
        videoWidth = if (hasVideoFrame) videoSize.width else 0,
        videoHeight = if (hasVideoFrame) videoSize.height else 0,
    )

    val renderCardContent: @Composable (Modifier) -> Unit = { cardModifier ->
        Box(
            modifier = cardModifier.clip(cardShape),
            contentAlignment = Alignment.Center,
        ) {
            MusicArtwork(
                coverUrl = coverUrl,
                bitmap = bitmap,
                modifier = Modifier.fillMaxSize(),
                shape = cardShape,
                rotate = false,
                playbackSpeed = playbackSpeed,
                coverStyle = MusicCoverStyle.APPLE_MUSIC_CARD,
                isPlaying = isPlaying,
                reduceMotion = reduceMotion,
                isDarkEnvironment = isDarkEnvironment,
                onClick = onClick,
            )
            if (player != null) {
                AndroidView(
                    factory = { ctx ->
                        (LayoutInflater.from(ctx).inflate(R.layout.view_player_texture, null, false) as PlayerView).apply {
                            useController = false
                            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                            isClickable = false
                            isFocusable = false
                        }
                    },
                    update = { view ->
                        if (view.player !== player) {
                            view.player = player
                        }
                        view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        view.alpha = if (hasVideoFrame) 1f else 0f
                    },
                    onRelease = { view ->
                        if (view.player === player) {
                            view.player = null
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(onClick = onClick),
                )
            }
            if (isCurrentSlot && showSubtitleOverlay) {
                PodcastCardSubtitleOverlay(
                    lyrics = lyrics,
                    fallbackPositionMs = fallbackPositionMs,
                    onOpenLyrics = onOpenLyrics,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }
    }

    if (fitInContainer) {
        BoxWithConstraints(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            val targetSize = resolvePodcastMediaCardSizeDp(
                availableWidthDp = maxWidth.value.toInt(),
                availableHeightDp = maxHeight.value.toInt(),
                videoWidth = if (hasVideoFrame) videoSize.width else 0,
                videoHeight = if (hasVideoFrame) videoSize.height else 0,
                isExpandedLayout = isExpandedLayout,
            )
            val animatedWidth by animateDpAsState(
                targetValue = targetSize.widthDp.dp,
                animationSpec = if (reduceMotion) snap() else softLandingSpring(),
                label = "podcast_media_card_width",
            )
            val animatedHeight by animateDpAsState(
                targetValue = targetSize.heightDp.dp,
                animationSpec = if (reduceMotion) snap() else softLandingSpring(),
                label = "podcast_media_card_height",
            )
            renderCardContent(Modifier.size(width = animatedWidth, height = animatedHeight))
        }
    } else {
        renderCardContent(modifier.aspectRatio(cardAspectRatio))
    }
}

@Composable
private fun PodcastCardSubtitleOverlay(
    lyrics: LyricDocument?,
    fallbackPositionMs: Long,
    onOpenLyrics: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val doc = lyrics ?: return
    val currentPosMs = LocalMusicPlaybackPositionState.current?.value ?: fallbackPositionMs
    val activeIndex = resolveActiveLyricIndex(doc, currentPosMs)
    val lineText = doc.lines.getOrNull(activeIndex)?.text?.trim().orEmpty()
    if (lineText.isEmpty()) return

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        AppText(
            text = lineText,
            color = Color(0xFFFFDE6A),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                shadow = androidx.compose.ui.graphics.Shadow(
                    color = Color.Black.copy(alpha = 0.85f),
                    blurRadius = 6f,
                ),
            ),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.52f))
                    )
                )
                .then(
                    if (onOpenLyrics != null) {
                        Modifier.clickable(onClick = onOpenLyrics)
                    } else Modifier
                )
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun PodcastCreatorAndTitleSection(
    artist: String,
    ownerMid: Long,
    title: String,
    description: String,
    isFollowing: Boolean,
    followStatusKnown: Boolean,
    onFollowClick: (() -> Unit)?,
    onAuthorClick: (() -> Unit)?,
    glassEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    liquidGlassTuning: LiquidGlassTuning,
    isDarkEnvironment: Boolean,
) {
    var titleOverflow by remember(title) { mutableStateOf(false) }
    var titleExpanded by remember(title) { mutableStateOf(false) }
    val canExpand = shouldShowPodcastTitleExpandToggle(titleOverflow, description)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val authorText = resolvePodcastAuthorDisplay(artist)
            AppText(
                text = if (artist.isBlank()) stringResource(R.string.w9u_podcast_unknown_author) else authorText,
                color = MusicContentColor,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .then(
                        if (onAuthorClick != null) Modifier.clickable(onClick = onAuthorClick) else Modifier
                    ),
            )
            if (onFollowClick != null) {
                val isFollowed = followStatusKnown && isFollowing
                val label = stringResource(
                    when {
                        !followStatusKnown -> R.string.w9u_podcast_follow_pending
                        isFollowed -> R.string.w9u_podcast_followed
                        else -> R.string.w9u_podcast_follow
                    }
                )
                val followShape = AppShapes.container(ContainerLevel.Pill).withGlassCorners(glassEnabled)
                val useGlass = glassEnabled && miuixBackdrop != null
                val containerColor = if (isFollowed) {
                    MusicContentColor.copy(alpha = 0.12f)
                } else {
                    MusicContentColor.copy(alpha = 0.20f)
                }
                val handleFollowClick = rememberFollowActionWithConfirmation(
                    targetKey = ownerMid,
                    userName = artist,
                    isFollowing = isFollowing,
                    onFollowClick = onFollowClick,
                )
                Box(
                    modifier = Modifier
                        .clip(followShape)
                        .then(
                            if (useGlass) {
                                Modifier.biliPaiFloatingDockShell(
                                    backdrop = miuixBackdrop,
                                    containerColor = containerColor,
                                    pressProgress = 0f,
                                    shape = followShape,
                                    enabled = true,
                                    blurEnabled = false,
                                    liquidGlassTuning = liquidGlassTuning,
                                )
                            } else {
                                Modifier.background(containerColor, followShape)
                            }
                        )
                        .clickable(onClick = handleFollowClick)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppText(
                        text = label,
                        color = if (isFollowed) {
                            MusicContentColor.copy(alpha = 0.70f)
                        } else {
                            MusicContentColor.copy(alpha = 0.94f)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        if (!titleExpanded) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = title,
                    color = MusicContentColor.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { result -> titleOverflow = result.hasVisualOverflow },
                    modifier = Modifier.weight(1f),
                )
                if (canExpand) {
                    Spacer(Modifier.width(8.dp))
                    AppText(
                        text = stringResource(R.string.w9u_podcast_expand),
                        color = MusicContentColor.copy(alpha = 0.94f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { titleExpanded = true }
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 132.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                AppText(
                    text = title,
                    color = MusicContentColor.copy(alpha = 0.94f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                if (description.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    AppText(
                        text = description.trim(),
                        color = MusicContentColor.copy(alpha = 0.68f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                AppText(
                    text = stringResource(R.string.w9u_podcast_collapse),
                    color = MusicContentColor.copy(alpha = 0.90f),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { titleExpanded = false }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun PodcastEngagementSpeedRow(
    likeCount: Int,
    commentCount: Int,
    favoriteCount: Int,
    shareCount: Int,
    isLiked: Boolean,
    isLikeStatusKnown: Boolean,
    isFavorited: Boolean,
    playbackSpeed: Float,
    onLikeClick: (() -> Unit)?,
    onCommentsClick: (() -> Unit)?,
    onFavoriteClick: (() -> Unit)?,
    onShareClick: (() -> Unit)?,
    onSpeedClick: (() -> Unit)?,
    onSpeedSelected: ((Float) -> Unit)? = null,
    glassEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    liquidGlassTuning: LiquidGlassTuning,
    isDarkEnvironment: Boolean,
) {
    val haptics = LocalHapticFeedback.current
    val lfmtCtx = androidx.compose.ui.platform.LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            PodcastEngagementActionItem(
                icon = if (isLiked) rememberAppLikeFilledIcon() else rememberAppLikeIcon(),
                label = formatPodcastActionCount(likeCount, stringResource(R.string.w9u_podcast_like)) { com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtCtx, it) },
                tint = when {
                    !isLikeStatusKnown -> MusicContentColor.copy(alpha = 0.36f)
                    isLiked -> MusicAccentColor
                    else -> MusicContentColor.copy(alpha = 0.92f)
                },
                enabled = onLikeClick != null && isLikeStatusKnown,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onLikeClick?.invoke()
                },
            )
            PodcastEngagementActionItem(
                icon = MusicPlayerIcons.Comments,
                label = formatPodcastActionCount(commentCount, stringResource(R.string.w9u_podcast_comment)) { com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtCtx, it) },
                tint = MusicContentColor.copy(alpha = 0.92f),
                enabled = onCommentsClick != null,
                onClick = { onCommentsClick?.invoke() },
            )
            PodcastEngagementActionItem(
                icon = if (isFavorited) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                label = formatPodcastActionCount(favoriteCount, stringResource(R.string.w9u_music_menu_favorite)) { com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtCtx, it) },
                tint = if (isFavorited) Color(0xFFFFD54F) else MusicContentColor.copy(alpha = 0.92f),
                enabled = onFavoriteClick != null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onFavoriteClick?.invoke()
                },
            )
            PodcastEngagementActionItem(
                icon = rememberAppShareIcon(),
                label = formatPodcastActionCount(shareCount, stringResource(R.string.w9u_music_menu_share)) { com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtCtx, it) },
                tint = MusicContentColor.copy(alpha = 0.92f),
                enabled = onShareClick != null,
                onClick = { onShareClick?.invoke() },
            )
        }

        val speedShape = AppShapes.container(ContainerLevel.Pill).withGlassCorners(glassEnabled)
        val useGlass = glassEnabled && miuixBackdrop != null
        val speedSurfaceColor = MusicContentColor.copy(alpha = 0.14f)
        var speedMenuExpanded by remember { mutableStateOf(false) }
        val speedOptions = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }
        val selectedSpeed = speedOptions.minByOrNull { kotlin.math.abs(it - playbackSpeed) } ?: 1.0f
        val openSpeedMenu: () -> Unit = {
            if (onSpeedSelected != null) {
                speedMenuExpanded = true
            } else {
                onSpeedClick?.invoke()
            }
        }
        AppGlassMenuAnchor(
            onOpen = openSpeedMenu,
        ) {
            AppExactTouchTargets {
                AppSurface(
                    onClick = openSpeedMenu,
                    enabled = onSpeedSelected != null || onSpeedClick != null,
                    shape = speedShape,
                    color = if (useGlass) Color.Transparent else speedSurfaceColor,
                    border = if (useGlass) null else BorderStroke(
                        width = 0.5.dp,
                        color = MusicContentColor.copy(alpha = 0.14f),
                    ),
                    modifier = Modifier
                        .appElasticPress()
                        .then(
                            if (useGlass) {
                                Modifier.biliPaiFloatingDockShell(
                                    backdrop = miuixBackdrop,
                                    containerColor = resolveBiliPaiBottomBarContainerColor(
                                        darkTheme = isDarkEnvironment,
                                        liquidGlassTuning = liquidGlassTuning,
                                    ),
                                    pressProgress = 0f,
                                    shape = speedShape,
                                    enabled = true,
                                    blurEnabled = false,
                                    liquidGlassTuning = liquidGlassTuning,
                                )
                            } else {
                                Modifier
                            }
                        ),
                ) {
                    AppText(
                        text = formatPodcastSpeedLabel(playbackSpeed),
                        color = MusicContentColor,
                        style = com.android.purebilibili.core.ui.appCompactChipBaseTextStyle(),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            if (onSpeedSelected != null) {
                PodcastAnchoredOptionMenu(
                    expanded = speedMenuExpanded,
                    onDismissRequest = { speedMenuExpanded = false },
                    title = stringResource(R.string.w9u_music_menu_speed),
                    options = speedOptions.map { speed ->
                        PodcastMenuOption(
                            value = speed,
                            label = formatPodcastSpeedLabel(speed),
                        )
                    },
                    selectedValue = selectedSpeed,
                    onSelect = { speed ->
                        speedMenuExpanded = false
                        onSpeedSelected(speed)
                    },
                    glassEnabled = glassEnabled,
                    miuixBackdrop = miuixBackdrop,
                    fallbackAlignment = PopupPositionProvider.Align.End,
                )
            }
        }
    }
}

@Composable
private fun PodcastEngagementActionItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(AppShapes.container(ContainerLevel.Chip))
            .appElasticPress()
            .then(
                if (enabled) Modifier.appActionClickable(onClick = onClick) else Modifier
            )
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        AppIcon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) tint else tint.copy(alpha = 0.40f),
            modifier = Modifier.size(24.dp),
        )
        AppText(
            text = label,
            color = MusicContentColor.copy(alpha = if (enabled) 0.72f else 0.36f),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun PodcastProgressSection(
    state: MusicPlayerUiState,
    isActiveSlot: Boolean = true,
    onSeek: (Long) -> Unit,
) {
    val duration = state.durationMs.coerceAtLeast(1L)
    val currentPositionMs = if (isActiveSlot) {
        LocalMusicPlaybackPositionState.current?.value ?: state.positionMs
    } else {
        0L
    }
    var draggedPosition by remember { mutableStateOf<Float?>(null) }
    val sliderValue = draggedPosition ?: currentPositionMs.coerceIn(0L, duration).toFloat()
    val displayedPositionMs = draggedPosition?.toLong() ?: currentPositionMs

    Column(modifier = Modifier.fillMaxWidth()) {
        MusicWavySlider(
            value = sliderValue,
            onValueChange = { draggedPosition = it },
            onValueChangeFinished = {
                draggedPosition?.let { onSeek(it.toLong()) }
                draggedPosition = null
            },
            valueRange = 0f..duration.toFloat(),
            wavy = false,
            capsuleStyle = false,
            activeColor = MusicContentColor.copy(alpha = if (draggedPosition != null) 0.98f else 0.88f),
            inactiveColor = MusicContentColor.copy(alpha = 0.26f),
            thumbColor = Color.White,
            hapticStep = (duration.toFloat() * 0.05f).coerceAtLeast(1_000f),
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val timeTextStyle = MaterialTheme.typography.labelSmall.withTabularNumbers()
            AppText(
                text = formatMusicTime(displayedPositionMs),
                color = MusicContentColor.copy(alpha = 0.65f),
                style = timeTextStyle,
            )
            AppText(
                text = formatMusicTime(state.durationMs.coerceAtLeast(0L)),
                color = MusicContentColor.copy(alpha = 0.65f),
                style = timeTextStyle,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PodcastTransportBar(
    state: MusicPlayerUiState,
    sleepTimerValue: String?,
    glassEnabled: Boolean,
    miuixBackdrop: MiuixBackdrop?,
    liquidGlassTuning: LiquidGlassTuning,
    isDarkEnvironment: Boolean,
    reduceMotion: Boolean,
    applyHingeDockParallax: Boolean = true,
    currentPositionProvider: () -> Long,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onPlayModeChange: (PlayMode) -> Unit,
    onShuffleEnabledChange: (Boolean) -> Unit,
    onSleepTimerClick: (() -> Unit)?,
    onQueueClick: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val transport = resolveMusicSecondaryTransport(state.playMode, state.shuffleEnabled)
    val playModeLabel = stringResource(
        when {
            transport.shuffleEnabled || state.playMode == com.android.purebilibili.feature.video.player.PlayMode.SHUFFLE ->
                R.string.w9u_podcast_mode_shuffle
            transport.repeatGlyph == MusicRepeatGlyph.ONE -> R.string.w9u_podcast_mode_repeat_one
            transport.repeatGlyph == MusicRepeatGlyph.ALL -> R.string.w9u_podcast_mode_repeat_all
            else -> R.string.w9u_podcast_mode_sequential
        }
    )
    val playModeIcon = when {
        transport.shuffleEnabled -> MusicPlayerIcons.Shuffle
        transport.repeatGlyph == MusicRepeatGlyph.ONE -> MusicPlayerIcons.RepeatOne
        transport.repeatGlyph == MusicRepeatGlyph.ALL -> MusicPlayerIcons.Repeat
        else -> MusicPlayerIcons.Queue
    }
    val rawSleepTimerShort = resolvePodcastSleepTimerShortLabel(sleepTimerValue)
    val sleepTimerActive = rawSleepTimerShort != "定时"
    val sleepTimerLabel = when (rawSleepTimerShort) {
        "定时" -> stringResource(R.string.w9u_podcast_timer)
        "播完停" -> stringResource(R.string.w9u_podcast_timer_stop_after_current)
        else -> rawSleepTimerShort
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .foldableHingeDockParallax(enabled = applyHingeDockParallax && !reduceMotion),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 1. 播放顺序（点按切换顺序/随机/单曲/循环，长按打开待播队列）
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .clip(AppShapes.container(ContainerLevel.Chip))
                .appElasticPress()
                .combinedClickable(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val (nextMode, nextShuffle) = resolveNextPodcastPlayMode(
                            mode = state.playMode,
                            shuffleEnabled = state.shuffleEnabled,
                        )
                        onShuffleEnabledChange(nextShuffle)
                        onPlayModeChange(nextMode)
                    },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onQueueClick()
                    },
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            AppIcon(
                imageVector = playModeIcon,
                contentDescription = stringResource(R.string.w9u_podcast_play_mode_cd, playModeLabel),
                tint = MusicContentColor.copy(alpha = 0.90f),
                modifier = Modifier.size(22.dp),
            )
            AppText(
                text = playModeLabel,
                color = MusicContentColor.copy(alpha = 0.72f),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }

        // 2. 快退 15 秒
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .appElasticPress()
                .appActionClickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSeek(
                        resolvePodcastSeekTargetMs(
                            currentPositionMs = currentPositionProvider(),
                            deltaMs = -PODCAST_SEEK_STEP_MS,
                            durationMs = state.durationMs,
                        )
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                imageVector = MusicPlayerIcons.SeekBackward15,
                contentDescription = stringResource(R.string.w9u_podcast_seek_back_15),
                tint = MusicContentColor.copy(alpha = 0.94f),
                modifier = Modifier.size(28.dp),
            )
        }

        // 3. 居中播放 / 暂停
        if (glassEnabled && miuixBackdrop != null) {
            MusicPlayPauseButton(
                state = state,
                onPlayPause = onPlayPause,
                sizeDp = 62,
                glassEnabled = true,
                miuixBackdrop = miuixBackdrop,
                liquidGlassTuning = liquidGlassTuning,
                isDarkEnvironment = isDarkEnvironment,
            )
        } else {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .appElasticPress()
                    .appActionClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onPlayPause,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (state.isBuffering) {
                    AppCircularProgressIndicator(
                        color = MusicContentColor,
                        modifier = Modifier.size(28.dp),
                    )
                } else {
                    AnimatedContent(
                        targetState = state.isPlaying,
                        transitionSpec = {
                            (fadeIn(tween(140)) + scaleIn(initialScale = 0.82f, animationSpec = tween(160))) togetherWith
                                (fadeOut(tween(110)) + scaleOut(targetScale = 0.82f, animationSpec = tween(120)))
                        },
                        label = "podcast-play-pause-icon",
                    ) { playing ->
                        AppIcon(
                            imageVector = if (playing) MusicPlayerIcons.Pause else MusicPlayerIcons.Play,
                            contentDescription = stringResource(if (playing) R.string.w9u_podcast_pause else R.string.w9u_podcast_play),
                            tint = MusicContentColor,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
            }
        }

        // 4. 快进 15 秒
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .appElasticPress()
                .appActionClickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSeek(
                        resolvePodcastSeekTargetMs(
                            currentPositionMs = currentPositionProvider(),
                            deltaMs = PODCAST_SEEK_STEP_MS,
                            durationMs = state.durationMs,
                        )
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                imageVector = MusicPlayerIcons.SeekForward15,
                contentDescription = stringResource(R.string.w9u_podcast_seek_forward_15),
                tint = MusicContentColor.copy(alpha = 0.94f),
                modifier = Modifier.size(28.dp),
            )
        }

        // 5. 定时关闭
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .clip(AppShapes.container(ContainerLevel.Chip))
                .appElasticPress()
                .then(
                    if (onSleepTimerClick != null) {
                        Modifier.appActionClickable { onSleepTimerClick() }
                    } else Modifier
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            AppIcon(
                imageVector = MusicPlayerIcons.Timer,
                contentDescription = stringResource(R.string.w9u_podcast_timer_cd, sleepTimerLabel),
                tint = if (sleepTimerActive) MusicAccentColor else MusicContentColor.copy(alpha = 0.90f),
                modifier = Modifier.size(22.dp),
            )
            AppText(
                text = sleepTimerLabel,
                color = if (sleepTimerActive) MusicAccentColor else MusicContentColor.copy(alpha = 0.72f),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
    }
}
