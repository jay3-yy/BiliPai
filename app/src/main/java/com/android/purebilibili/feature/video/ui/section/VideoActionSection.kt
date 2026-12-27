// File: feature/video/ui/section/VideoActionSection.kt
package com.android.purebilibili.feature.video.ui.section

import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.appElasticPress
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.appActionWithFeedback
import com.android.purebilibili.core.ui.components.AppText

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.android.purebilibili.core.ui.components.appCombinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import com.android.purebilibili.core.theme.LocalAppUiStyle
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.rememberAppCoinIcon
import com.android.purebilibili.core.ui.rememberAppCommentIcon
import com.android.purebilibili.core.ui.rememberAppDownloadIcon
import com.android.purebilibili.core.ui.rememberAppLikeFilledIcon
import com.android.purebilibili.core.ui.rememberAppLikeIcon
import com.android.purebilibili.core.ui.rememberAppShareIcon
import com.android.purebilibili.core.ui.rememberAppWatchLaterIcon
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.feature.video.ui.components.FavoriteFolderMenuControl
import com.android.purebilibili.feature.video.ui.components.favoriteFolderMenuSource
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.data.model.response.ViewInfo
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import com.android.purebilibili.feature.video.ui.feedback.VideoActionCountRequests
import com.android.purebilibili.feature.video.ui.feedback.VideoActionCountText
import com.android.purebilibili.feature.video.ui.feedback.shouldAnimateVideoActionActivation
import kotlinx.coroutines.launch
import com.android.purebilibili.feature.video.ui.feedback.rememberVideoTriplePressState
import com.android.purebilibili.feature.video.ui.feedback.downloadActionAnchor
import com.android.purebilibili.feature.video.ui.feedback.favoriteActionAnchor
import com.android.purebilibili.feature.video.ui.feedback.likeBurstAnchor
import com.android.purebilibili.feature.video.ui.feedback.resolveVideoDetailActionActiveColors
import com.android.purebilibili.feature.video.ui.feedback.resolveVideoActionCountTint
import com.android.purebilibili.feature.video.ui.feedback.resolveVideoActionTint
import androidx.compose.ui.res.stringResource

internal fun shouldStartTriplePress(longPressConfirmed: Boolean): Boolean {
    return longPressConfirmed
}

internal fun shouldCancelTriplePressOnRelease(
    isTriplePressing: Boolean,
    tripleCompleted: Boolean
): Boolean {
    return isTriplePressing && !tripleCompleted
}

internal fun resolveVideoDetailShareActionText(
    shareCount: Int,
    context: android.content.Context? = com.android.purebilibili.core.network.NetworkModule.appContext,
    statFormatter: (Long) -> String = FormatUtils::formatStat,
): String {
    return if (shareCount > 0) {
        statFormatter(shareCount.toLong())
    } else {
        context?.getString(R.string.w10v_share) ?: "分享"
    }
}

internal const val VIDEO_DETAIL_BASE_ACTION_COUNT = 7

internal fun resolveVideoDetailActionRowItemSpacing(actionCount: Int): Dp {
    return if (actionCount >= 6) 0.dp else 2.dp
}

internal fun resolveVideoDetailActionButtonHorizontalPadding(actionCount: Int): Dp {
    return if (actionCount >= 6) 2.dp else 4.dp
}

/**
 * Video Action Section Components
 *
 * Contains components for user interaction:
 * - ActionButtonsRow: Like, coin, favorite, triple, comment buttons
 * - BiliActionButton: Bilibili official style button
 * - ActionButton: Enhanced action button with animations
 *
 * Requirement Reference: AC3.2 - User action components in dedicated file
 */

/**
 * Action Buttons Row (Bilibili official style: icon + number, no circle background)
 */
@Composable
fun ActionButtonsRow(
    info: ViewInfo,
    isFavorited: Boolean = false,
    isLiked: Boolean = false,
    likeStatusKnown: Boolean = false,
    isDisliked: Boolean = false,
    coinCount: Int = 0,
    downloadProgress: Float = -1f,  //  -1 = 未下载, 0-1 = 进度, 1 = 已完成
    isInWatchLater: Boolean = false,  //  稍后再看状态
    onFavoriteClick: () -> Unit = {},
    onLikeClick: () -> Unit = {},
    onDislikeClick: () -> Unit = {},
    onCoinClick: () -> Unit = {},
    onTripleClick: () -> Unit = {},
    onCommentClick: () -> Unit,
    onDownloadClick: () -> Unit = {},  //  下载点击
    onWatchLaterClick: () -> Unit = {},  //  稍后再看点击
    onFavoriteLongClick: () -> Unit = {}, // [New] 长按收藏
    onShareClick: () -> Unit = {},
    showCommentAction: Boolean = true,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val uiStyle = LocalAppUiStyle.current
    val activeColors = remember(
        uiStyle,
        colorScheme.primary,
        colorScheme.secondary
    ) {
        resolveVideoDetailActionActiveColors(
            primary = colorScheme.primary,
            secondary = colorScheme.secondary,
            uiStyle = uiStyle,
        )
    }
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS)
    val countRequests = remember(info.bvid) { VideoActionCountRequests() }
    var dislikeRequest by remember(info.bvid) { mutableIntStateOf(0) }
    val latestOnLikeClick by rememberUpdatedState(onLikeClick)
    val triplePress = rememberVideoTriplePressState(info.bvid, likeStatusKnown) {
        countRequests.requestTriple()
        haptic(HapticType.MEDIUM)
        onTripleClick()
    }
    val tripleProgressProvider = remember(triplePress) { { triplePress.progress } }
    LaunchedEffect(triplePress.isPressing) {
        if (triplePress.isPressing) haptic(HapticType.LIGHT)
    }

    val shareIcon = rememberAppShareIcon()
    val watchLaterIcon = rememberAppWatchLaterIcon()
    val downloadIcon = rememberAppDownloadIcon()
    val actionCount = VIDEO_DETAIL_BASE_ACTION_COUNT + if (showCommentAction) 1 else 0 // like/dislike/coin/fav/share/watchLater/cache[+comment]
    val itemSpacing = resolveVideoDetailActionRowItemSpacing(actionCount)
    val buttonHorizontalPadding = resolveVideoDetailActionButtonHorizontalPadding(actionCount)

    // 不再对整行做 animateContentSize：状态回填时动画尺寸会放大“跳动”观感，
    // 行高本身由各按钮的固定尺寸保证稳定。
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(itemSpacing),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Like - 支持长按触发三连
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                // 点赞状态未确认时不再渲染空图标占位：直接按“未点赞”的默认样式渲染，
                // 这样首帧就是一个完整可读的按钮，避免空白→图标 pop-in 造成的闪烁。
                val hideActionNumbers = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.focusViewingHideStatsEnabled
                TripleProgressActionButton(
                    icon = if (isLiked) rememberAppLikeFilledIcon() else rememberAppLikeIcon(),
                    text = if (hideActionNumbers) stringResource(R.string.w10v_like) else com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, info.stat.like.toLong()),
                    isActive = isLiked,
                    activeColor = activeColors.primaryAction,
                    progressProvider = tripleProgressProvider,
                    countAnimationRequest = countRequests.like,
                    countValue = info.stat.like,
                    countIdentity = info.bvid,
                    onClick = {
                        if (likeStatusKnown) {
                            haptic(HapticType.LIGHT)
                            countRequests.requestLike()
                            latestOnLikeClick()
                        }
                    },
                    horizontalPadding = buttonHorizontalPadding,
                    modifier = Modifier
                        .likeBurstAnchor()
                        .pointerInput(info.bvid, likeStatusKnown) {
                            if (!likeStatusKnown) return@pointerInput
                            // Progress must not be a pointerInput key: its frame updates would
                            // cancel the very long press that is filling the progress rings.
                            detectTapGestures(
                                onTap = {
                                    haptic(HapticType.LIGHT)
                                    countRequests.requestLike()
                                    latestOnLikeClick()
                                },
                                onLongPress = { triplePress.start() },
                                onPress = {
                                    try {
                                        tryAwaitRelease()
                                    } finally {
                                        triplePress.release()
                                    }
                                },
                            )
                        },
                    disableInternalClick = true
                )
            }

            // Dislike - 点踩（与点赞互斥，官方不展示点踩数，固定显示文字）
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                TripleProgressActionButton(
                    icon = if (isDisliked) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown,
                    text = stringResource(R.string.w10v_dislike),
                    isActive = isDisliked,
                    activeColor = activeColors.primaryAction,
                    progress = 0f,
                    countIdentity = info.bvid,
                    countAnimationRequest = dislikeRequest,
                    onClick = {
                        dislikeRequest++
                        onDislikeClick()
                    },
                    horizontalPadding = buttonHorizontalPadding
                )
            }

            // Coin
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                val hideCoinNumber = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.focusViewingHideStatsEnabled
                TripleProgressActionButton(
                    icon = rememberAppCoinIcon(),
                    text = if (hideCoinNumber) stringResource(R.string.w10v_coin) else com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, info.stat.coin.toLong()),
                    isActive = coinCount > 0,
                    activeColor = activeColors.primaryAction,
                    progressProvider = tripleProgressProvider,
                    countAnimationRequest = countRequests.coin,
                    countValue = info.stat.coin,
                    countIdentity = info.bvid,
                    onClick = {
                        haptic(HapticType.LIGHT)
                        countRequests.requestCoin()
                        onCoinClick()
                    },
                    horizontalPadding = buttonHorizontalPadding
                )
            }

            if (showCommentAction) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val hideCommentNumber = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.focusViewingHideStatsEnabled
                    BiliActionButton(
                        icon = rememberAppCommentIcon(),
                        text = if (hideCommentNumber) stringResource(R.string.w10v_comments) else stringResource(R.string.w10v_comments_count_fmt, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, info.stat.reply.toLong())),
                        isActive = false,
                        activeColor = activeColors.primaryAction,
                        onClick = onCommentClick,
                        horizontalPadding = buttonHorizontalPadding
                    )
                }
            }

            // Favorite
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                val hideFavNumber = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.focusViewingHideStatsEnabled
                TripleProgressActionButton(
                    icon = if (isFavorited) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                    text = if (hideFavNumber) stringResource(R.string.w10v_favorite) else com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, info.stat.favorite.toLong()),
                    isActive = isFavorited,
                    activeColor = activeColors.primaryAction,
                    progressProvider = tripleProgressProvider,
                    countAnimationRequest = countRequests.favorite,
                    countValue = info.stat.favorite,
                    countIdentity = info.bvid,
                    onClick = {
                        haptic(HapticType.LIGHT)
                        countRequests.requestFavorite()
                        onFavoriteClick()
                    },
                    onLongClick = {
                        countRequests.requestFavorite()
                        onFavoriteLongClick()
                    },
                    horizontalPadding = buttonHorizontalPadding,
                    modifier = Modifier.favoriteFolderMenuSource(FavoriteFolderMenuControl.DETAIL).favoriteActionAnchor()
                )
            }

            // Share
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                com.android.purebilibili.feature.video.share.VideoShareActionAnchor(onShareClick) { anchoredShare ->
                    BiliActionButton(
                        icon = shareIcon,
                        text = resolveVideoDetailShareActionText(info.stat.share, context = lfmtContext) { com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, it) },
                        isActive = false,
                        activeColor = activeColors.primaryAction,
                        onClick = anchoredShare,
                        horizontalPadding = buttonHorizontalPadding
                    )
                }
            }

            //  稍后再看
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                BiliActionButton(
                    icon = watchLaterIcon,
                    text = stringResource(if (isInWatchLater) R.string.w10v_added_short else R.string.w10v_watch_later_short),
                    isActive = isInWatchLater,
                    activeColor = activeColors.watchLater,
                    onClick = onWatchLaterClick,
                    horizontalPadding = buttonHorizontalPadding
                )
            }

            //  Download
            val downloadText = when {
                downloadProgress >= 1f -> stringResource(R.string.w10v_cached_short)
                downloadProgress >= 0f -> "${(downloadProgress * 100).toInt()}%"
                else -> stringResource(R.string.w10v_cache_short)
            }
            val isDownloaded = downloadProgress >= 1f
            val isDownloading = downloadProgress in 0f..0.99f
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.downloadActionAnchor()) {
                    BiliActionButton(
                        icon = if (isDownloaded) Icons.Outlined.Check else downloadIcon,
                        text = downloadText,
                        isActive = isDownloaded || isDownloading,
                        activeColor = if (isDownloaded) {
                            activeColors.downloaded
                        } else {
                            activeColors.downloadInProgress
                        },
                        onClick = onDownloadClick,
                        horizontalPadding = buttonHorizontalPadding
                    )
                }
            }

        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun TripleProgressActionButton(
    icon: ImageVector,
    text: String,
    isActive: Boolean,
    activeColor: Color,
    progress: Float = 0f,
    progressProvider: (() -> Float)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    disableInternalClick: Boolean = false,
    countAnimationRequest: Int = 0,
    countIdentity: Any? = Unit,
    countValue: Int? = null,
    horizontalPadding: Dp = 4.dp
) {
    val feedbackClick = appActionWithFeedback(com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS, onClick)
    val interactionSource = remember { MutableInteractionSource() }
    val inactiveTint = AppContentColors.secondaryText()
    val iconTint = resolveVideoActionTint(
        isActive = isActive,
        activeColor = activeColor,
        inactiveColor = inactiveTint
    )
    val textTint = resolveVideoActionCountTint(
        isActive = isActive,
        activeColor = activeColor,
        inactiveColor = inactiveTint
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .appElasticPress(
                enabled = !disableInternalClick,
                dragEnabled = onLongClick == null,
            )
            .then(
                if (disableInternalClick) {
                    Modifier
                } else {
                    Modifier.appCombinedClickable(
                        longPressScene = com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS,
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = feedbackClick,
                        onLongClick = onLongClick
                    )
                }
            )
            .padding(horizontal = horizontalPadding, vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier.size(28.dp),
            contentAlignment = Alignment.Center
        ) {
            val reducedMotion = com.android.purebilibili.core.ui.LocalSystemReduceMotion.current ||
                !com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current
            val popScale = remember(countIdentity) { androidx.compose.animation.core.Animatable(1f) }
            val burstProgress = remember(countIdentity) { androidx.compose.animation.core.Animatable(0f) }
            var wasActive by remember(countIdentity) { mutableStateOf(isActive) }
            var consumedRequest by remember(countIdentity) { mutableIntStateOf(countAnimationRequest) }
            LaunchedEffect(countIdentity, isActive, reducedMotion) {
                // 状态回填不代表用户点击。取消激活时也消费请求，避免下次刷新误播。
                val animateActivation = shouldAnimateVideoActionActivation(
                    wasActive, isActive, countAnimationRequest, consumedRequest, reducedMotion,
                )
                wasActive = isActive
                consumedRequest = countAnimationRequest
                if (animateActivation) {
                    launch {
                        popScale.snapTo(0.84f)
                        popScale.animateTo(
                            targetValue = 1f,
                            initialVelocity = 3.2f,
                            animationSpec = spring(
                                dampingRatio = 0.48f,
                                stiffness = 560f,
                                visibilityThreshold = 0.002f,
                            ),
                        )
                    }
                    launch {
                        burstProgress.snapTo(0.01f)
                        burstProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 340, easing = AppMotionEasing.EmphasizedEnter),
                        )
                        burstProgress.snapTo(0f)
                    }
                } else {
                    popScale.snapTo(1f)
                    burstProgress.snapTo(0f)
                }
            }
            Canvas(modifier = Modifier.size(28.dp)) {
                val currentProgress = progressProvider?.invoke() ?: progress
                if (currentProgress <= 0f) return@Canvas
                val stroke = 2.5.dp.toPx()
                val diameter = size.minDimension - stroke
                val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)

                drawArc(
                    color = activeColor.copy(alpha = 0.18f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = 360f * currentProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }

            // 激活瞬态单次矢量光环与微星芒（仅在 false->true 播放 340ms，静止态零绘制、零重组）
            Spacer(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        val b = burstProgress.value
                        if (b <= 0.001f || b >= 0.999f) return@drawBehind
                        val fade = (1f - b) * (1f - b)
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val maxRadius = size.minDimension * 0.62f
                        drawCircle(
                            color = activeColor.copy(alpha = 0.42f * fade),
                            radius = maxRadius * (0.42f + 0.62f * b),
                            center = center,
                            style = Stroke(width = (1.6f * (1f - 0.5f * b)).dp.toPx()),
                        )
                        val rayCount = 6
                        val innerR = maxRadius * (0.55f + 0.40f * b)
                        val outerR = maxRadius * (0.72f + 0.46f * b)
                        val rayStroke = 1.4.dp.toPx()
                        for (i in 0 until rayCount) {
                            val angleRad = (i * (360.0 / rayCount) - 90.0) * kotlin.math.PI / 180.0
                            val cosA = kotlin.math.cos(angleRad).toFloat()
                            val sinA = kotlin.math.sin(angleRad).toFloat()
                            drawLine(
                                color = activeColor.copy(alpha = 0.65f * fade),
                                start = Offset(center.x + cosA * innerR, center.y + sinA * innerR),
                                end = Offset(center.x + cosA * outerR, center.y + sinA * outerR),
                                strokeWidth = rayStroke,
                                cap = StrokeCap.Round,
                            )
                        }
                    },
            )

            // 只绘制当前图标，操作反馈由缩放和粒子承担。
            AppIcon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(24.dp).graphicsLayer {
                    scaleX = popScale.value
                    scaleY = popScale.value
                },
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        VideoActionCountText(
            text = text,
            request = countAnimationRequest,
            identity = countIdentity,
            countValue = countValue,
            color = textTint,
            fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
        )
    }
}

/**
 * 一键三连长按按钮 - 长按显示点赞、投币、收藏三个图标的圆形进度条
 */
@Composable
private fun TripleLikeActionButton(
    isLiked: Boolean,
    likeCount: String,
    coinCount: String,
    isFavorited: Boolean,
    favoriteCount: String,
    hasCoin: Boolean,
    onLikeClick: () -> Unit,
    onTripleComplete: () -> Unit,
    onProgressChange: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val richHaptics = com.android.purebilibili.core.ui.rememberScaledRichHapticFeedback(
        com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS,
    )
    val cadenceTracker = remember {
        com.android.purebilibili.feature.video.ui.feedback.TriplePressHapticCadenceTracker()
    }

    // 长按进度状态
    var isLongPressing by remember { mutableStateOf(false) }
    val progressDuration = 1500 // 1.5 秒
    val latestOnProgressChange by rememberUpdatedState(onProgressChange)
    val latestOnTripleComplete by rememberUpdatedState(onTripleComplete)

    // 进度动画
    val animatedProgressState = animateFloatAsState(
        targetValue = if (isLongPressing) 1f else 0f,
        animationSpec = if (isLongPressing) {
            tween(durationMillis = progressDuration, easing = LinearEasing)
        } else {
            tween(durationMillis = 200, easing = AppMotionEasing.M1Standard)
        },
        label = "tripleLikeProgress",
        finishedListener = { progress ->
            if (progress >= 1f && isLongPressing) {
                cadenceTracker.onProgress(1f)?.let { cue ->
                    com.android.purebilibili.feature.video.ui.feedback.performTriplePressScaledRichHapticCue(
                        richHaptics = richHaptics,
                        cue = cue,
                        progress = 1f,
                    )
                }
                latestOnTripleComplete()
                isLongPressing = false
            }
        }
    )

    LaunchedEffect(animatedProgressState, isLongPressing) {
        if (!isLongPressing) cadenceTracker.reset()
        snapshotFlow { animatedProgressState.value }.collect { progress ->
            latestOnProgressChange(progress)
            if (isLongPressing && progress > 0f && progress < 1f) {
                cadenceTracker.onProgress(progress)?.let { cue ->
                    com.android.purebilibili.feature.video.ui.feedback.performTriplePressScaledRichHapticCue(
                        richHaptics = richHaptics,
                        cue = cue,
                        progress = progress,
                    )
                }
            }
        }
    }

    // 仅在跨过显隐阈值时重组，避免 1.5s 蓄力期间每帧重组整个按钮组。
    val showCoinPreview by remember { derivedStateOf { animatedProgressState.value > 0.05f } }
    val showFavPreview by remember { derivedStateOf { animatedProgressState.value > 0.1f } }
    val progressProvider: () -> Float = { animatedProgressState.value }

    // 显示三个图标的进度
    Row(
        horizontalArrangement = Arrangement.spacedBy((-8).dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isLongPressing = true
                        val released = tryAwaitRelease()
                        val progressAtRelease = animatedProgressState.value
                        isLongPressing = false
                        if (released && progressAtRelease < 0.1f) {
                            onLikeClick()
                        }
                    }
                )
            }
    ) {
        // 点赞图标
        TripleProgressIcon(
            icon = if (isLiked) rememberAppLikeFilledIcon() else rememberAppLikeIcon(),
            text = likeCount,
            progress = 0f,
            progressProvider = progressProvider,
            progressColor = AppContentColors.accent(),
            isActive = isLiked
        )

        // 投币图标 (只在长按时显示)
        androidx.compose.animation.AnimatedVisibility(
            visible = showCoinPreview,
            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(),
            exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut()
        ) {
            TripleProgressIcon(
                icon = rememberAppCoinIcon(),
                text = coinCount,
                progress = 0f,
                progressProvider = progressProvider,
                progressColor = AppContentColors.accent(),
                isActive = hasCoin
            )
        }

        // 收藏图标 (只在长按时显示)
        androidx.compose.animation.AnimatedVisibility(
            visible = showFavPreview,
            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(),
            exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut()
        ) {
            TripleProgressIcon(
                icon = if (isFavorited) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                text = favoriteCount,
                progress = 0f,
                progressProvider = progressProvider,
                progressColor = AppContentColors.accent(),
                isActive = isFavorited
            )
        }
    }
}

/**
 * 带圆形进度环的图标（进度值支持延迟至 drawBehind 阶段读取，零重组）。
 */
@Composable
fun TripleProgressIcon(
    icon: ImageVector,
    text: String,
    progress: Float,
    progressColor: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    progressProvider: (() -> Float)? = null,
) {
    val inactiveTint = AppContentColors.secondaryText()
    val iconTint = resolveVideoActionTint(
        isActive = isActive,
        activeColor = progressColor,
        inactiveColor = inactiveTint
    )
    val textTint = resolveVideoActionCountTint(
        isActive = isActive,
        activeColor = progressColor,
        inactiveColor = inactiveTint
    )
    val iconSize = 24.dp
    val ringSize = iconSize
    val strokeWidth = 2.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(ringSize)
                .drawBehind {
                    val currentProgress = (progressProvider?.invoke() ?: progress).coerceIn(0f, 1f)
                    if (currentProgress <= 0f) return@drawBehind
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
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = progressColor,
                        startAngle = -90f,
                        sweepAngle = 360f * currentProgress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            // 图标
            AppIcon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(iconSize)
            )
        }

        Spacer(modifier = Modifier.height(2.dp))
        AppText(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = textTint,
            fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1
        )
    }
}

/**
 * Bilibili Official Style Action Button - icon + number, no circle background
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun BiliActionButton(
    icon: ImageVector,
    text: String,
    isActive: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null, // [New] Long click support
    enableActivePulse: Boolean = false,
    horizontalPadding: Dp = 4.dp,
    enabled: Boolean = true,
) {
    val feedbackClick = appActionWithFeedback(com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS, onClick)
    val interactionSource = remember { MutableInteractionSource() }

    // Active state pulse animation: impulse-driven single spring cycle (no mid-air pause)
    val pulseScale = remember { androidx.compose.animation.core.Animatable(1f) }
    var wasActive by remember { mutableStateOf(isActive) }
    LaunchedEffect(isActive, enableActivePulse) {
        val activated = isActive && !wasActive
        wasActive = isActive
        if (!enableActivePulse) {
            pulseScale.snapTo(1f)
        } else if (activated) {
            pulseScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.55f,
                    stiffness = 700f,
                ),
                initialVelocity = 4.2f,
            )
        }
    }

    val inactiveTint = AppContentColors.secondaryText()
    val iconTint = resolveVideoActionTint(
        isActive = isActive,
        activeColor = activeColor,
        inactiveColor = inactiveTint
    )
    val textTint = resolveVideoActionCountTint(
        isActive = isActive,
        activeColor = activeColor,
        inactiveColor = inactiveTint
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .appElasticPress(enabled = enabled, dragEnabled = onLongClick == null)
            .graphicsLayer {
                scaleX = pulseScale.value
                scaleY = pulseScale.value
            }
            .appCombinedClickable(
                longPressScene = com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS,
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = feedbackClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = horizontalPadding, vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier.size(28.dp),
            contentAlignment = Alignment.Center
        ) {
            AppIcon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        AppText(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = textTint,
            fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )
    }
}

/**
 * Enhanced Action Button - with press animation and colored icon
 */
@Composable
fun ActionButton(
    icon: ImageVector,
    text: String,
    isActive: Boolean = false,
    iconColor: Color = Color.Unspecified,
    iconSize: Dp = 24.dp,
    onClick: () -> Unit = {}
) {
    val feedbackClick = appActionWithFeedback(com.android.purebilibili.core.ui.AppHapticScene.VIDEO_ACTIONS, onClick)
    val resolvedIconColor = iconColor.takeOrElse {
        if (isActive) AppContentColors.accent() else AppContentColors.secondaryText()
    }
    val isDark = com.android.purebilibili.core.ui.isAppInDarkTheme()

    val interactionSource = remember { MutableInteractionSource() }

    // Heartbeat pulse animation - triggered only when transitioning from inactive to active
    val pulseScale = remember { androidx.compose.animation.core.Animatable(1f) }
    var wasActive by remember { mutableStateOf(isActive) }
    LaunchedEffect(isActive) {
        val activated = isActive && !wasActive
        wasActive = isActive
        if (activated) {
            pulseScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.52f,
                    stiffness = 650f,
                ),
                initialVelocity = 5.4f,
            )
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .padding(vertical = 2.dp)
            .width(56.dp)
            .heightIn(min = com.android.purebilibili.core.ui.AppChromeSizeTokens.MinimumTouchTarget)
            .appElasticPress()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = androidx.compose.ui.semantics.Role.Button,
            ) { feedbackClick() }
    ) {
        // Icon container - uses colored background, higher alpha in dark mode
        Box(
            modifier = Modifier
                .size(38.dp)
                .graphicsLayer {
                    scaleX = pulseScale.value
                    scaleY = pulseScale.value
                }
                .clip(CircleShape)
                .background(resolvedIconColor.copy(alpha = if (isDark) 0.15f else 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            AppIcon(
                imageVector = icon,
                contentDescription = null,
                tint = resolvedIconColor,
                modifier = Modifier.size(iconSize)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        AppText(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (isActive) resolvedIconColor else AppContentColors.secondaryText(),
            fontWeight = FontWeight.Normal,
            maxLines = 1
        )
    }
}
