package com.android.purebilibili.feature.video.ui.overlay.glass

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.feature.video.ui.overlay.*

import com.android.purebilibili.core.ui.components.rememberFollowActionWithConfirmation
import com.android.purebilibili.core.ui.MediaContrastPalette

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.MoreVert
import com.android.purebilibili.feature.video.ui.components.PlaybackSpeed
import com.android.purebilibili.feature.video.ui.components.glass.DolbyBadge
import com.android.purebilibili.feature.video.ui.components.glass.HiResBadge
import com.android.purebilibili.feature.video.ui.feedback.followActionAnchor
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio

import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppIconButtonDefaults
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.AppModalBottomSheet
import kotlinx.coroutines.launch
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.VideoshotData
import com.android.purebilibili.data.model.response.UgcSeason
import com.android.purebilibili.feature.video.ui.components.CollectionRow
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

internal fun shouldShowPortraitViewCount(viewCount: Int, compactMode: Boolean): Boolean {
    return viewCount > 0 && !compactMode
}

internal fun shouldShowPortraitTopMoreAction(): Boolean = false

internal fun resolvePortraitProgressTimeLabel(
    positionMs: Long,
    durationMs: Long
): String {
    val safeDurationMs = durationMs.coerceAtLeast(0L)
    val safePositionMs = if (safeDurationMs > 0L) {
        positionMs.coerceIn(0L, safeDurationMs)
    } else {
        positionMs.coerceAtLeast(0L)
    }
    return "${FormatUtils.formatDuration(safePositionMs)} / ${FormatUtils.formatDuration(safeDurationMs)}"
}

/**
 * 竖屏全屏覆盖层 (B站官方风格) - 重构版
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortraitFullscreenOverlay(
    title: String,
    declarations: List<String> = emptyList(),
    ugcSeason: UgcSeason? = null,
    currentBvid: String = "",
    currentCid: Long = 0L,
    authorName: String = "",
    authorFace: String = "",
    staff: List<com.android.purebilibili.data.model.response.VideoStaff> = emptyList(),
    ownerMid: Long = 0L,
    onStaffMemberClick: (Long) -> Unit = {},
    isPlaying: Boolean,
    progress: PlayerProgress = PlayerProgress(),
    progressProvider: (() -> PlayerProgress)? = null,

    // 互动数据
    statView: Int = 0,
    statLike: Int = 0,
    statCoin: Int = 0,
    statDanmaku: Int = 0,
    statReply: Int = 0,
    statFavorite: Int = 0,
    statShare: Int = 0,

    // 互动状态
    isLiked: Boolean,
    likeStatusKnown: Boolean,
    isCoined: Boolean,
    isFavorited: Boolean,
    onLikeClick: () -> Unit,
    onLikeLongClick: () -> Unit = {},
    onCoinClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onFavoriteLongClick: () -> Unit = {},
    onCommentClick: (() -> Unit)? = null,
    onShareClick: () -> Unit = {},

    // 关注状态 (Follow status)
    isFollowing: Boolean = false,
    followStatusKnown: Boolean,
    onFollowClick: () -> Unit = {},

    // [新增] 详情点击
    onDetailClick: () -> Unit = {},
    onTitleClick: () -> Unit = {},
    onAuthorClick: () -> Unit = {},

    // 控制状态
    currentSpeed: Float,
    currentQualityLabel: String,
    currentAudioQualityLabel: String,
    isHiResAudioSelected: Boolean,
    isDolbyAudioSelected: Boolean,
    currentRatio: VideoAspectRatio,
    danmakuEnabled: Boolean,
    isStatusBarHidden: Boolean,

    // 显示状态
    showControls: Boolean = true,
    commentExpansionProgress: Float = 0f,
    commentExpansionProgressProvider: () -> Float = { commentExpansionProgress },
    videoshotData: VideoshotData? = null,
    videoAspectRatio: Float? = null,
    isPlaybackRecovering: Boolean = false,

    // 回调
    onBack: () -> Unit,
    onHomeClick: () -> Unit = onBack,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onSeekStart: () -> Unit = {},
    seekPositionMs: Long = progress.current,
    seekPositionProvider: (() -> Long)? = null,
    isSeekScrubbing: Boolean = false,
    onSeekDragStart: (Long) -> Unit = {},
    onSeekDragUpdate: (Long) -> Unit = {},
    onSeekDragCancel: () -> Unit = {},
    onSpeedClick: () -> Unit,
    onQualityClick: () -> Unit,
    onAudioQualityClick: () -> Unit,
    onRatioClick: () -> Unit,
    showSubtitleChip: Boolean = false,
    subtitleEnabled: Boolean = false,
    onSubtitleClick: () -> Unit = {},
    onDanmakuToggle: () -> Unit,
    onDanmakuInputClick: () -> Unit,
    onToggleStatusBar: () -> Unit,
    onRotateToLandscape: () -> Unit,
    onSearchClick: () -> Unit = {},
    isAudioOnly: Boolean = false,
    onAudioModeClick: (() -> Unit)? = null,
    onMoreClick: () -> Unit = {},

    playbackReady: Boolean = true,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val layoutPolicy = remember(configuration.screenWidthDp) {
        resolvePortraitFullscreenOverlayLayoutPolicy(
            widthDp = configuration.screenWidthDp
        )
    }
    val progressLayoutPolicy = remember(configuration.screenWidthDp) {
        resolvePortraitProgressBarLayoutPolicy(
            widthDp = configuration.screenWidthDp
        )
    }
    val density = LocalDensity.current
    val maxCommentOverlayOffsetPx = with(density) { 24.dp.toPx() }
    val commentOverlayVisible by remember(commentExpansionProgressProvider) {
        androidx.compose.runtime.derivedStateOf {
            (1f - commentExpansionProgressProvider().coerceIn(0f, 1f)) > 0.001f
        }
    }
    val backdropHostEnabled =
        com.android.purebilibili.core.ui.LocalAppThemeConfig.current.playerGlassEnabled &&
            com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current

    PlayerControlsBackdropHost(
        enabled = backdropHostEnabled,
        modifier = modifier.fillMaxSize(),
    ) {

        // 控件层动画
        AnimatedVisibility(
            visible = showControls && commentOverlayVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = commentExpansionProgressProvider().coerceIn(0f, 1f)
                            alpha = (1f - p).coerceIn(0f, 1f)
                            translationY = -(maxCommentOverlayOffsetPx * p)
                        }
                ) {
                    PortraitReadableTextScrims(layoutPolicy = layoutPolicy)
                }

                // 1. 顶部栏 (返回 + 观看人数)
                PortraitTopControlBar(
                    layoutPolicy = layoutPolicy,
                    onBack = onBack,
                    onHomeClick = onHomeClick,
                    viewCount = statView,
                    onSearchClick = onSearchClick,
                    isAudioOnly = isAudioOnly,
                    onAudioModeClick = onAudioModeClick,
                    onMoreClick = onMoreClick,
                    modifier = Modifier.graphicsLayer {
                        val p = commentExpansionProgressProvider().coerceIn(0f, 1f)
                        alpha = (1f - p).coerceIn(0f, 1f)
                        translationY = -(maxCommentOverlayOffsetPx * p)
                    }
                )

                // 2. 右侧互动栏 (不再包含头像)
                key(currentBvid) {
                    PortraitInteractionBar(
                        isLiked = isLiked,
                        likeStatusKnown = likeStatusKnown,
                        likeCount = statLike,
                        isCoined = isCoined,
                        coinCount = statCoin,
                        isFavorited = isFavorited,
                        favoriteCount = statFavorite,
                        commentCount = statReply.takeIf { it > 0 } ?: statDanmaku, // 优先用评论数，没有则用弹幕数代替展示
                        shareCount = statShare,
                        onLikeClick = onLikeClick,
                        onLikeLongClick = onLikeLongClick,
                        onCoinClick = onCoinClick,
                        onFavoriteClick = onFavoriteClick,
                        onFavoriteLongClick = onFavoriteLongClick,
                        onCommentClick = onCommentClick,
                        onShareClick = onShareClick,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .graphicsLayer {
                                val p = commentExpansionProgressProvider().coerceIn(0f, 1f)
                                alpha = (1f - p).coerceIn(0f, 1f)
                                translationX = maxCommentOverlayOffsetPx * p
                            }
                    )
                }

                // 3. 底部区域 (信息 + 进度条 + 输入栏占位)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = commentExpansionProgressProvider().coerceIn(0f, 1f)
                            alpha = (1f - p).coerceIn(0f, 1f)
                            translationY = maxCommentOverlayOffsetPx * p
                        }
                ) {
                    // 视频信息 (Video Info)
                    // Portrait metadata stays plain, including nested follow/collection controls.
                    // Scope the opt-out here so player chrome keeps its configured glass material.
                    val infoThemeConfig = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
                    CompositionLocalProvider(
                        com.android.purebilibili.core.ui.LocalAppThemeConfig provides infoThemeConfig.copy(liquidGlassEnabled = false, popupGlassEnabled = false, playerGlassEnabled = false),
                        LocalPlayerControlGlassEnabled provides false,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(layoutPolicy.infoWidthFraction)
                                .padding(horizontal = layoutPolicy.infoHorizontalPaddingDp.dp)
                                .padding(bottom = layoutPolicy.infoBottomPaddingDp.dp),
                        ) {
                            PortraitVideoInfo(
                                layoutPolicy = layoutPolicy,
                                authorName = authorName,
                                authorFace = authorFace,
                                staff = staff,
                                ownerMid = ownerMid,
                                onStaffMemberClick = onStaffMemberClick,
                                title = title,
                                declarations = declarations,
                                ugcSeason = ugcSeason,
                                currentBvid = currentBvid,
                                currentCid = currentCid,
                                isPlaying = isPlaying,
                                onCollectionClick = onDetailClick,
                                isFollowing = isFollowing,
                                followStatusKnown = followStatusKnown,
                                onFollowClick = onFollowClick,
                                onTitleClick = onTitleClick,
                                onAuthorClick = onAuthorClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                            )
                        }

                    }

                    PortraitProgressControlStrip(
                        timeLabel = resolvePortraitProgressTimeLabel(
                            positionMs = if (isSeekScrubbing) seekPositionMs else progress.current,
                            durationMs = progress.duration
                        ),
                        currentSpeed = currentSpeed,
                        currentQualityLabel = currentQualityLabel,
                        currentAudioQualityLabel = currentAudioQualityLabel,
                        isHiResAudioSelected = isHiResAudioSelected,
                        isDolbyAudioSelected = isDolbyAudioSelected,
                        currentRatioLabel = currentRatio.displayName,
                        showSubtitleChip = showSubtitleChip,
                        subtitleEnabled = subtitleEnabled,
                        onSpeedClick = onSpeedClick,
                        onQualityClick = onQualityClick,
                        onAudioQualityClick = onAudioQualityClick,
                        onRatioClick = onRatioClick,
                        onSubtitleClick = onSubtitleClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = progressLayoutPolicy.horizontalPaddingDp.dp)
                            .padding(bottom = 2.dp)
                    )

                    // 底部进度条 (Progress Bar)：在独立作用域读取 progressProvider，避免进度刷新带动整个竖屏控制层重组
                    PortraitProgressBarSlot(
                        progressProvider = progressProvider ?: { progress },
                        seekPositionProvider = seekPositionProvider,
                        fallbackSeekPositionMs = seekPositionMs,
                        isSeekScrubbing = isSeekScrubbing,
                        onSeek = onSeek,
                        onSeekStart = onSeekStart,
                        onSeekDragStart = onSeekDragStart,
                        onSeekDragUpdate = onSeekDragUpdate,
                        onSeekDragCancel = onSeekDragCancel,
                        videoshotData = videoshotData,
                        videoAspectRatio = videoAspectRatio,
                    )

                    // 底部输入栏占位 (Input Bar Spacer)
                    // Input Bar height is usually around 50-60dp.
                    // Since Input Bar is an overlay at Alignment.BottomCenter in the outer Box (see below),
                    // we need to add a spacer here so the progress bar sits *above* the input bar, not behind it.
                    // Or, we render the Input Bar *here* in the Column?
                    // "PortraitBottomInputBar" logic:
                    // If we put it here, it will be stacked.
                    // Let's verify where PortraitBottomInputBar is placed in the original code.
                    // Original: Modifier.align(Alignment.BottomCenter)

                    // Let's add a Spacer. Assuming Input Bar height ~50dp + margins.
                    Spacer(
                        modifier = Modifier.height(
                            (layoutPolicy.bottomInputSpacerHeightDp + layoutPolicy.bottomInputLiftDp).dp
                        )
                    )
                }

                // 4. 底部输入栏 (Input Bar) - Keep strict bottom alignment (Overlay)
                PortraitBottomInputBar(
                    onInputClick = onDanmakuInputClick,
                    danmakuEnabled = danmakuEnabled,
                    onDanmakuToggle = onDanmakuToggle,
                    onRotateClick = onRotateToLandscape,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = layoutPolicy.bottomInputLiftDp.dp)
                        .graphicsLayer {
                            val p = commentExpansionProgressProvider().coerceIn(0f, 1f)
                            alpha = (1f - p).coerceIn(0f, 1f)
                            translationY = maxCommentOverlayOffsetPx * p
                        }
                )

                AnimatedVisibility(
                    visible = isPlaybackRecovering,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Box {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            com.android.purebilibili.feature.video.ui.overlay.BiliTvAnimatedBufferingIndicator(
                                tint = AppContentColors.accent(),
                                size = 32.dp,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            AppText(
                                text = stringResource(R.string.w9v_loading_resuming),
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                            )
                        }
                    }
                }
            }
        }

        CenterPlaybackControl(
            visible = showControls && playbackReady && !isPlaybackRecovering &&
                !isSeekScrubbing && commentOverlayVisible,
            isPlaying = isPlaying,
            onPlayPause = onPlayPause,
            diameter = 72.dp,
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    val p = commentExpansionProgressProvider().coerceIn(0f, 1f)
                    alpha = (1f - p).coerceIn(0f, 1f)
                },
        )

        // 控件隐藏时仍显示底部细进度条，方便随时感知播放进度
        if (!showControls) {
            PersistentBottomProgressBar(
                progressProvider = progressProvider ?: { progress },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun PortraitProgressBarSlot(
    progressProvider: () -> PlayerProgress,
    seekPositionProvider: (() -> Long)?,
    fallbackSeekPositionMs: Long,
    isSeekScrubbing: Boolean,
    onSeek: (Long) -> Unit,
    onSeekStart: () -> Unit,
    onSeekDragStart: (Long) -> Unit,
    onSeekDragUpdate: (Long) -> Unit,
    onSeekDragCancel: () -> Unit,
    videoshotData: VideoshotData?,
    videoAspectRatio: Float?,
) {
    val currentProgress = progressProvider()
    PortraitBottomContainer(
        progress = if (currentProgress.duration > 0L) {
            currentProgress.current.toFloat() / currentProgress.duration.toFloat()
        } else {
            0f
        },
        duration = currentProgress.duration,
        bufferProgress = if (currentProgress.duration > 0L) {
            currentProgress.buffered.toFloat() / currentProgress.duration.toFloat()
        } else {
            0f
        },
        seekPositionMs = seekPositionProvider?.invoke() ?: fallbackSeekPositionMs,
        isSeekScrubbing = isSeekScrubbing,
        onSeek = onSeek,
        onSeekStart = onSeekStart,
        onSeekDragStart = onSeekDragStart,
        onSeekDragUpdate = onSeekDragUpdate,
        onSeekDragCancel = onSeekDragCancel,
        videoshotData = videoshotData,
        videoAspectRatio = videoAspectRatio,
    )
}

@Composable
private fun PortraitReadableTextScrims(
    layoutPolicy: PortraitFullscreenOverlayLayoutPolicy
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // 亮色视频会吞掉白色标题和顶部图标，只在文字覆盖区下方加渐变暗层。
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(layoutPolicy.topScrimHeightDp.dp)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Black.copy(alpha = layoutPolicy.topScrimStartAlpha),
                            1f to Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(layoutPolicy.bottomTextScrimHeightDp.dp)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            0.42f to Color.Black.copy(alpha = layoutPolicy.bottomTextScrimEndAlpha * 0.46f),
                            1f to Color.Black.copy(alpha = layoutPolicy.bottomTextScrimEndAlpha)
                        )
                    )
                )
        )
    }
}

@Composable
private fun PortraitProgressControlStrip(
    timeLabel: String,
    currentSpeed: Float,
    currentQualityLabel: String,
    currentAudioQualityLabel: String,
    isHiResAudioSelected: Boolean,
    isDolbyAudioSelected: Boolean,
    currentRatioLabel: String,
    showSubtitleChip: Boolean = false,
    subtitleEnabled: Boolean = false,
    onSpeedClick: () -> Unit,
    onQualityClick: () -> Unit,
    onAudioQualityClick: () -> Unit,
    onRatioClick: () -> Unit,
    onSubtitleClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        // Keep the time readout closer to the progress bar on portrait video.
        modifier = modifier.height(46.dp).padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlayerControlGlassDock(enabled = true) {
            AppText(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                text = timeLabel,
                color = Color.White.copy(alpha = 0.86f),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium)
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        if (showSubtitleChip) {
            PortraitChromeChip(
                label = stringResource(R.string.w9v_entry_subtitles),
                highlighted = subtitleEnabled,
                highlightedColor = AppContentColors.accent(),
                onClick = onSubtitleClick
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        PortraitChromeChip(
            label = currentAudioQualityLabel,
            highlighted = false,
            showHiResBadge = isHiResAudioSelected,
            showDolbyBadge = isDolbyAudioSelected,
            onClick = onAudioQualityClick
        )
        Spacer(modifier = Modifier.width(8.dp))
        PortraitChromeChip(
            label = currentQualityLabel,
            highlighted = false,
            onClick = onQualityClick
        )
        Spacer(modifier = Modifier.width(8.dp))
        PortraitChromeChip(
            label = currentRatioLabel,
            highlighted = false,
            onClick = onRatioClick
        )
        Spacer(modifier = Modifier.width(8.dp))
        PortraitChromeChip(
            label = PlaybackSpeed.formatSpeed(currentSpeed),
            highlighted = currentSpeed != 1.0f,
            onClick = onSpeedClick
        )
    }
}

@Composable
private fun PortraitChromeChip(
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showHiResBadge: Boolean = false,
    showDolbyBadge: Boolean = false,
    highlightedColor: Color = MaterialTheme.colorScheme.primaryFixed,
) {
    val glass = LocalPlayerControlGlassEnabled.current
    PlayerControlGlassDock(enabled = true, modifier = modifier) {
        AppSurface(
            onClick = onClick,
            modifier = Modifier,
            shape = AppShapes.container(ContainerLevel.Pill),
            color = if (glass) Color.Transparent else Color.White.copy(alpha = 0.14f),
            contentColor = if (highlighted) {
                highlightedColor
            } else {
                Color.White
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppText(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showHiResBadge) {
                    Spacer(modifier = Modifier.width(4.dp))
                    HiResBadge()
                }
                if (showDolbyBadge) {
                    Spacer(modifier = Modifier.width(4.dp))
                    DolbyBadge()
                }
            }
        }
    }
}

/**
 * 顶部控制区
 */
@Composable
private fun PortraitTopControlBar(
    layoutPolicy: PortraitFullscreenOverlayLayoutPolicy,
    onBack: () -> Unit,
    onHomeClick: () -> Unit,
    viewCount: Int,
    onSearchClick: () -> Unit,
    isAudioOnly: Boolean = false,
    onAudioModeClick: (() -> Unit)? = null,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(
                horizontal = layoutPolicy.topHorizontalPaddingDp.dp,
                vertical = layoutPolicy.topVerticalPaddingDp.dp
            ),
    ) {
        // 左侧：返回 + 观看人数
        Row(
            modifier = Modifier.align(Alignment.CenterStart),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PortraitGlassIconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp)
            ) {
                AppIcon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.w9v_back),
                    tint = Color.White,
                    modifier = Modifier.size(layoutPolicy.topBackIconSizeDp.dp)
                )
            }
            PortraitGlassIconButton(
                onClick = onHomeClick,
                modifier = Modifier.size(48.dp)
            ) {
                AppIcon(
                    imageVector = Icons.Outlined.Home,
                    contentDescription = stringResource(R.string.w9v_main_screen),
                    tint = Color.White,
                    modifier = Modifier.size(layoutPolicy.topBackIconSizeDp.dp)
                )
            }
            Spacer(modifier = Modifier.width(layoutPolicy.topViewCountStartSpacingDp.dp))
            if (shouldShowPortraitViewCount(viewCount = viewCount, compactMode = layoutPolicy.compactMode)) {
                PlayerControlGlassDock(enabled = true) {
                    AppText(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        text = stringResource(R.string.w9v_stat_views_fmt, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, viewCount.toLong())),
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = layoutPolicy.topViewCountFontSp.sp
                    )
                }
            }
        }

        // 右上角功能区
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(layoutPolicy.topActionSpacingDp.dp)
        ) {
            if (onAudioModeClick != null) {
                PortraitGlassIconButton(onClick = onAudioModeClick) {
                    AppIcon(
                        imageVector = androidx.compose.material.icons.Icons.Outlined.Headphones,
                        contentDescription = stringResource(if (isAudioOnly) R.string.w9v_entry_exit_listen_video else R.string.w9v_entry_listen_video),
                        tint = if (isAudioOnly) AppContentColors.accent() else Color.White,
                        modifier = Modifier.size(layoutPolicy.topActionIconSizeDp.dp)
                    )
                }
            }
            PortraitGlassIconButton(onClick = onSearchClick) {
                AppIcon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.w9v_search),
                    tint = Color.White,
                    modifier = Modifier.size(layoutPolicy.topActionIconSizeDp.dp)
                )
            }
            if (shouldShowPortraitTopMoreAction()) {
                PortraitGlassIconButton(onClick = onMoreClick) {
                    AppIcon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.w9v_menu),
                        tint = Color.White,
                        modifier = Modifier.size(layoutPolicy.topActionIconSizeDp.dp)
                    )
                }
            }
        }
    }
}

/**
 * 底部视频信息 (重构：头像在左下角)
 */
@Composable
private fun PortraitVideoInfo(
    layoutPolicy: PortraitFullscreenOverlayLayoutPolicy,
    authorName: String,
    authorFace: String,
    staff: List<com.android.purebilibili.data.model.response.VideoStaff> = emptyList(),
    ownerMid: Long = 0L,
    onStaffMemberClick: (Long) -> Unit = {},
    title: String,
    declarations: List<String> = emptyList(),
    ugcSeason: UgcSeason? = null,
    currentBvid: String = "",
    currentCid: Long = 0L,
    isPlaying: Boolean = false,
    onCollectionClick: () -> Unit = {},
    isFollowing: Boolean,
    followStatusKnown: Boolean,
    onFollowClick: () -> Unit,
    onTitleClick: () -> Unit,
    onAuthorClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
    ) {
        var showStaffSheet by remember { mutableStateOf(false) }
        // 联合创作：UP 之外的成员；官方样式为多头像叠放 + 「等 N 人联合创作 ˅」
        val coCreators = remember(staff, ownerMid) {
            staff.filter { it.mid != ownerMid && (it.mid > 0L || it.name.isNotBlank()) }
        }
        val isCoCreation = staff.size > 1 && coCreators.isNotEmpty()

        // 第一行：头像 + 名字 + 关注按钮
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(bottom = layoutPolicy.authorRowBottomPaddingDp.dp)
                .clickable { onAuthorClick() }
        ) {
            // 头像（联合创作时 UP 头像后叠放成员头像）
            if (authorFace.isNotEmpty()) {
                PageAwareAsyncImage(
                    model = FormatUtils.fixImageUrl(
                        authorFace
                    ),
                    contentDescription = authorName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(layoutPolicy.avatarSizeDp.dp)
                        .clip(CircleShape)
                        .background(MediaContrastPalette.ControlSurface)
                )
                Spacer(modifier = Modifier.width(layoutPolicy.avatarNameSpacingDp.dp))
            }
            if (isCoCreation) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { showStaffSheet = true }
                ) {
                    coCreators.take(2).forEachIndexed { index, member ->
                        PageAwareAsyncImage(
                            model = FormatUtils.fixImageUrl(
                                member.face
                            ),
                            contentDescription = member.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .offset(x = if (index == 0) 0.dp else (-(layoutPolicy.avatarSizeDp * 0.28f)).dp)
                                .size(layoutPolicy.avatarSizeDp.dp)
                                .clip(CircleShape)
                                .background(MediaContrastPalette.ControlSurface)
                                .border(1.dp, Color.Black.copy(alpha = 0.6f), CircleShape)
                        )
                    }
                    Spacer(modifier = Modifier.width(layoutPolicy.avatarNameSpacingDp.dp))
                }
            }

            // 名字（seed 未带 owner 时勿只渲染裸 `@`）
            AppText(
                text = com.android.purebilibili.feature.video.ui.pager.resolvePortraitAuthorLabel(authorName),
                color = Color.White,
                fontSize = layoutPolicy.authorNameFontSp.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f, fill = false),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isCoCreation) {
                Spacer(modifier = Modifier.width(6.dp))
                AppText(
                    text = stringResource(R.string.w9v_joint_creation_more_fmt, staff.size),
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = (layoutPolicy.authorNameFontSp - 1).coerceAtLeast(9).sp,
                    maxLines = 1,
                    modifier = Modifier.clickable { showStaffSheet = true }
                )
            }

            Spacer(modifier = Modifier.width(layoutPolicy.avatarNameSpacingDp.dp))

            // 关注按钮
            val isFollowed = followStatusKnown && isFollowing
            val buttonColor = if (!followStatusKnown || isFollowed) Color.White.copy(alpha = 0.2f) else AppContentColors.accent()
            val contentColor = if (LocalPlayerControlGlassEnabled.current) Color.White else if (!followStatusKnown || isFollowed) Color.White.copy(alpha = 0.7f) else AppContentColors.onAccent()
            val buttonText = stringResource(if (!followStatusKnown) R.string.w9v_follow_pending else if (isFollowed) R.string.w9v_followed else R.string.w9v_follow)
            val iconVisible = followStatusKnown && !isFollowed

            PlayerControlGlassDock(
                enabled = true,
                shape = RoundedCornerShape(layoutPolicy.followButtonCornerRadiusDp.dp),
                modifier = Modifier
                    .heightIn(min = layoutPolicy.followButtonHeightDp.dp)
                    .followActionAnchor(),
            ) {
                AppSurface(
                    shape = RoundedCornerShape(layoutPolicy.followButtonCornerRadiusDp.dp),
                    color = if (LocalPlayerControlGlassEnabled.current) Color.Transparent else buttonColor,
                    modifier = Modifier
                        .heightIn(min = layoutPolicy.followButtonHeightDp.dp)
                        .clickable(
                            onClickLabel = if (followStatusKnown) null else stringResource(R.string.w9v_follow_recheck_and_follow),
                            onClick = rememberFollowActionWithConfirmation(
                                targetKey = ownerMid,
                                userName = authorName,
                                isFollowing = isFollowing,
                                onFollowClick = onFollowClick,
                            ),
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = layoutPolicy.followButtonHorizontalPaddingDp.dp)
                    ) {
                        if (iconVisible) {
                            AppIcon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(layoutPolicy.followIconSizeDp.dp)
                            )
                            Spacer(modifier = Modifier.width(layoutPolicy.followIconSpacingDp.dp))
                        }
                        AppText(
                            text = buttonText,
                            maxLines = 1,
                            softWrap = false,
                            color = contentColor,
                            fontSize = layoutPolicy.followTextFontSp.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 第二行：标题
        AppText(
            text = title,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = layoutPolicy.titleFontSp.sp,
            maxLines = 3,
            lineHeight = layoutPolicy.titleLineHeightSp.sp,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.clickable { onTitleClick() }
        )
        if (declarations.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(top = 6.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                declarations.forEach { message ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(14.dp),
                        )
                        AppText(
                            text = message,
                            style = MaterialTheme.typography.bodySmall.copy(
                                shadow = androidx.compose.ui.graphics.Shadow(
                                    color = Color.Black,
                                    blurRadius = 3f,
                                ),
                            ),
                            color = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.weight(1f),
                            tapToCopyEnabled = false,
                        )
                    }
                }
            }
        }
        if (ugcSeason != null && ugcSeason.id > 0L) {
            CollectionRow(
                    ugcSeason = ugcSeason,
                    currentBvid = currentBvid,
                    currentCid = currentCid,
                    isPlaying = isPlaying,
                    immersive = true,
                    onClick = onCollectionClick,
                    modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        if (showStaffSheet && isCoCreation) {
            PortraitStaffSheet(
                staff = staff,
                ownerMid = ownerMid,
                onMemberClick = { member ->
                    showStaffSheet = false
                    onStaffMemberClick(member)
                },
                onDismiss = { showStaffSheet = false }
            )
        }
    }
}

/** 联合创作成员列表：与官方一致展示头像 / 昵称 / 分工，UP 以外成员可关注、可进主页。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PortraitStaffSheet(
    staff: List<com.android.purebilibili.data.model.response.VideoStaff>,
    ownerMid: Long,
    onMemberClick: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    // 成员关注状态：null=查询中；followStateChanges 与全局动作同步。
    val followStates = remember(staff) { mutableStateMapOf<Long, Boolean>() }
    LaunchedEffect(staff) {
        staff.filter { it.mid > 0L && it.mid != ownerMid }.forEach { member ->
            followStates[member.mid] =
                com.android.purebilibili.data.repository.ActionRepository
                    .checkFollowStatus(member.mid)
        }
    }
    LaunchedEffect(Unit) {
        com.android.purebilibili.data.repository.ActionRepository.followStateChanges.collect { change ->
            if (followStates.containsKey(change.mid)) {
                followStates[change.mid] = change.isFollowing
            }
        }
    }
    val scope = rememberCoroutineScope()
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = AppContentColors.primaryText()
    ) {
        AppText(
            text = stringResource(R.string.w9v_joint_creation_total_fmt, staff.size),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
        )
        staff.forEach { member ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = member.mid > 0L) { onMemberClick(member.mid) }
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                PageAwareAsyncImage(
                    model = FormatUtils.fixImageUrl(
                        member.face
                    ),
                    contentDescription = member.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = member.name.ifBlank { stringResource(R.string.w9v_user_mid_fmt, member.mid) },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (member.title.isNotBlank()) {
                        AppText(
                            text = member.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.secondaryText()
                        )
                    }
                }
                if (member.mid > 0L && member.mid != ownerMid) {
                    val isFollowing = followStates[member.mid] ?: false
                    AppSurface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isFollowing) {
                            AppContentColors.primaryText().copy(alpha = 0.12f)
                        } else {
                            AppContentColors.accent()
                        },
                        modifier = Modifier.clickable(
                            onClick = rememberFollowActionWithConfirmation(
                                targetKey = member.mid,
                                userName = member.name,
                                isFollowing = isFollowing,
                                onFollowClick = {
                                    scope.launch {
                                        val target = !isFollowing
                                        val ok = com.android.purebilibili.data.repository.ActionRepository
                                            .followUser(member.mid, target)
                                            .getOrDefault(false)
                                        if (ok) followStates[member.mid] = target
                                    }
                                },
                            ),
                        )
                    ) {
                        AppText(
                            text = stringResource(if (isFollowing) R.string.w9v_followed else R.string.w9v_follow),
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isFollowing) {
                                AppContentColors.primaryText().copy(alpha = 0.72f)
                            } else {
                                AppContentColors.onAccent()
                            },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                } else if (member.mid == ownerMid) {
                    AppText(
                        text = stringResource(R.string.w9v_up_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.accent()
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
        }
        Spacer(modifier = Modifier.navigationBarsPadding().height(12.dp))
    }
}

@Composable
private fun PortraitGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier.size(48.dp),
    content: @Composable () -> Unit,
) {
    PlayerControlGlassDock(enabled = true, modifier = modifier, shape = CircleShape) {
        AppIconButton(
            onClick = onClick,
            modifier = Modifier.fillMaxSize(),
            colors = AppIconButtonDefaults.colors(containerColor = Color.Transparent),
            content = content,
        )
    }
}
